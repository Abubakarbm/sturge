package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The review flow: which card comes next, Again cards returning, limits and the record. */
class ReviewSessionTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 24);
    private static final LocalDateTime START = TODAY.atTime(18, 0);

    private StudyLibrary lib;
    private Subject subject;
    private final List<Flashcard> cards = new ArrayList<>();

    /** Six reviewed cards, due 6, 5, 4, 3, 2 and 1 days ago, so the queue order is c0 … c5. */
    @BeforeEach
    void setUp() {
        lib = new StudyLibrary();
        subject = lib.addSubject("Analysis 2");
        Topic t = lib.addTopic(subject, "Power series");
        for (int i = 0; i < 6; i++) {
            Flashcard c = lib.addCard(t, "q" + i, "a" + i);
            c.addReview(new ReviewLog(TODAY.minusDays(20), Rating.GOOD, 6, 2.5));
            c.setDueDate(TODAY.minusDays(6 - i));
            cards.add(c);
        }
    }

    private ReviewSession session(int limit) {
        return new ReviewSession(ReviewQueue.build(lib, TODAY, null), new SM2Scheduler(), TODAY, limit, null, START);
    }

    /** Rates whatever is showing and returns which card it was. */
    private Flashcard answer(ReviewSession s, Rating r) {
        Flashcard c = s.current();
        s.rate(r);
        return c;
    }

    @Test
    void cardsComeInQueueOrderAndTheSessionEnds() {
        ReviewSession s = session(0);
        for (int i = 0; i < 6; i++) assertSame(cards.get(i), answer(s, Rating.GOOD));
        assertTrue(s.isFinished());
        assertNull(s.current());
    }

    @Test
    void theLimitCapsHowManyDueCardsAreTaken() {
        ReviewSession s = session(2);
        answer(s, Rating.GOOD);
        answer(s, Rating.GOOD);
        assertTrue(s.isFinished());
        assertFalse(cards.get(1).isDue(TODAY), "answered cards are rescheduled");
        assertTrue(cards.get(2).isDue(TODAY), "card 3 was never shown, so it is still due");
    }

    @Test
    void anAgainCardReturnsAfterThreeOtherCards() {
        ReviewSession s = session(0);
        Flashcard missed = answer(s, Rating.AGAIN);              // step 1: c0 missed
        List<Flashcard> next = new ArrayList<>();
        for (int i = 0; i < 4; i++) next.add(answer(s, Rating.GOOD));
        assertEquals(List.of(cards.get(1), cards.get(2), cards.get(3), missed), next);
    }

    @Test
    void anAgainCardComesBackAtOnceWhenNothingElseIsLeft() {
        ReviewSession s = session(1);
        Flashcard missed = answer(s, Rating.AGAIN);
        assertSame(missed, s.current(), "no other card left, so no reason to wait");
        answer(s, Rating.GOOD);
        assertTrue(s.isFinished());
    }

    @Test
    void aCardKeepsReturningUntilItIsNotAgain() {
        ReviewSession s = session(1);
        answer(s, Rating.AGAIN);
        answer(s, Rating.AGAIN);
        answer(s, Rating.AGAIN);
        assertFalse(s.isFinished());
        answer(s, Rating.HARD);
        assertTrue(s.isFinished());
        assertEquals(4, cards.get(0).getHistory().size() - 1, "four answers logged on top of the old one");
    }

    @Test
    void relearnedCardsDoNotCountTowardsTheLimit() {
        ReviewSession s = session(2);
        Flashcard missed = answer(s, Rating.AGAIN);
        Flashcard second = answer(s, Rating.GOOD);
        assertSame(cards.get(1), second);
        assertSame(missed, answer(s, Rating.GOOD), "the limit of 2 new cards is reached; the Again card still returns");
        assertTrue(s.isFinished());
    }

    @Test
    void progressCountsDoneAndRemaining() {
        ReviewSession s = session(3);
        assertEquals(0, s.done());
        assertEquals(3, s.remaining());
        answer(s, Rating.AGAIN);
        assertEquals(0, s.done(), "a missed card is not done yet");
        assertEquals(3, s.remaining());
        answer(s, Rating.GOOD);
        assertEquals(1, s.done());
        assertEquals(2, s.remaining());
    }

    @Test
    void ratingReschedulesTheCardThroughTheScheduler() {
        ReviewSession s = session(1);
        int days = s.previewDays(Rating.GOOD);
        Flashcard c = answer(s, Rating.GOOD);
        assertEquals(TODAY.plusDays(days), c.getDueDate());
    }

    @Test
    void theRecordCountsCardsAnswersAndAccuracy() {
        ReviewSession s = session(2);
        answer(s, Rating.AGAIN);
        answer(s, Rating.GOOD);
        answer(s, Rating.EASY);
        StudySession r = s.toRecord(START.plusMinutes(5));
        assertEquals(2, r.getCards());
        assertEquals(3, r.getReviews());
        assertEquals(1, r.count(Rating.AGAIN));
        assertEquals(2.0 / 3, r.getAccuracy(), 1e-9);
        assertEquals(300, r.getLength().getSeconds());
        assertEquals("All subjects", r.getSubjectName());
    }

    @Test
    void endingEarlyRecordsOnlyWhatWasAnswered() {
        ReviewSession s = session(0);
        answer(s, Rating.GOOD);
        StudySession r = s.toRecord(START.plusMinutes(1));
        assertEquals(1, r.getCards());
        assertEquals(1, r.getReviews());
    }

    @Test
    void aSubjectSessionOnlyShowsThatSubject() {
        Subject other = lib.addSubject("Probability");
        Flashcard foreign = lib.addCard(lib.addTopic(other, "Bayes"), "q", "a");
        foreign.setDueDate(TODAY); // a new card is due on the real creation date; pin it to the test's date
        ReviewSession s = new ReviewSession(ReviewQueue.build(lib, TODAY, other), new SM2Scheduler(),
                TODAY, 0, other, START);
        assertSame(foreign, answer(s, Rating.GOOD));
        assertTrue(s.isFinished());
        assertEquals("Probability", s.toRecord(START).getSubjectName());
    }

    @Test
    void anEmptySessionIsFinishedAtOnceAndCannotBeRated() {
        ReviewSession s = new ReviewSession(ReviewQueue.build(new StudyLibrary(), TODAY, null),
                new SM2Scheduler(), TODAY, 0, null, START);
        assertTrue(s.isFinished());
        assertThrows(IllegalStateException.class, () -> s.rate(Rating.GOOD));
    }
}
