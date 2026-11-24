package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which cards are due, and in what order the PriorityQueue hands them out. */
class ReviewQueueTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);

    private StudyLibrary lib;
    private Subject analysis, prob;
    private Topic series, limits, cond;

    @BeforeEach
    void setUp() {
        lib = new StudyLibrary();
        analysis = lib.addSubject("Analysis 2");
        prob = lib.addSubject("Probability");
        series = lib.addTopic(analysis, "Power series");
        limits = lib.addTopic(analysis, "Limits");
        cond = lib.addTopic(prob, "Conditional probability");
    }

    /** A card that has been reviewed before and falls due {@code daysAgo} days before today. */
    private Flashcard reviewed(Topic t, String q, int daysAgo) {
        Flashcard c = lib.addCard(t, q, "answer");
        c.addReview(new ReviewLog(TODAY.minusDays(10), Rating.GOOD, 3, 2.5));
        c.setDueDate(TODAY.minusDays(daysAgo));
        return c;
    }

    private Flashcard fresh(Topic t, String q) {
        Flashcard c = lib.addCard(t, q, "answer");
        c.setDueDate(TODAY.minusDays(30)); // created long ago, still never reviewed
        return c;
    }

    @Test
    void onlyDueCardsAreQueued() {
        Flashcard due = reviewed(series, "due", 0);
        reviewed(series, "tomorrow", -1);
        ReviewQueue q = ReviewQueue.build(lib, TODAY, null);
        assertEquals(List.of(due), q.toOrderedList());
    }

    @Test
    void moreOverdueComesFirst() {
        Flashcard a = reviewed(series, "1 day late", 1);
        Flashcard b = reviewed(series, "5 days late", 5);
        Flashcard c = reviewed(series, "on time", 0);
        assertEquals(List.of(b, a, c), ReviewQueue.build(lib, TODAY, null).toOrderedList());
    }

    @Test
    void aNearDeadlineOutranksOverdueCards() {
        Flashcard late = reviewed(cond, "7 days late", 7);
        Flashcard exam = reviewed(series, "exam tomorrow", 0);
        Deadline mid = new Deadline("Midterm", DeadlineType.MIDTERM, TODAY.plusDays(1), 8);
        mid.coverTopic(series);
        lib.addDeadline(mid);

        ReviewQueue q = ReviewQueue.build(lib, TODAY, null);
        assertEquals(14, q.priorityOf(exam), "0 days late + boost 14");
        assertEquals(7, q.priorityOf(late));
        assertEquals(exam, q.poll());
    }

    @Test
    void boostFallsLinearlyAndStopsAfterTwoWeeks() {
        assertEquals(15, DeadlineAnalyzer.boost(0));
        assertEquals(8, DeadlineAnalyzer.boost(7));
        assertEquals(1, DeadlineAnalyzer.boost(14));
        assertEquals(0, DeadlineAnalyzer.boost(15));
        assertEquals(0, DeadlineAnalyzer.boost(-1), "a past deadline no longer helps");
    }

    @Test
    void completedOrFarDeadlinesGiveNoBoost() {
        Flashcard c = reviewed(series, "q", 0);
        Deadline done = new Deadline("Homework", DeadlineType.HOMEWORK, TODAY.plusDays(2), 3);
        done.coverTopic(series);
        done.setCompleted(true);
        lib.addDeadline(done);
        Deadline far = new Deadline("Final exam", DeadlineType.EXAM, TODAY.plusDays(40), 20);
        far.coverTopic(series);
        lib.addDeadline(far);
        assertEquals(0, ReviewQueue.build(lib, TODAY, null).priorityOf(c));
    }

    @Test
    void theNearerOfTwoDeadlinesCounts() {
        Flashcard c = reviewed(series, "q", 0);
        Deadline soon = new Deadline("Quiz", DeadlineType.OTHER, TODAY.plusDays(2), 1);
        Deadline later = new Deadline("Midterm", DeadlineType.MIDTERM, TODAY.plusDays(10), 8);
        soon.coverTopic(series);
        later.coverTopic(series);
        lib.addDeadline(later);
        lib.addDeadline(soon);
        assertEquals(13, ReviewQueue.build(lib, TODAY, null).priorityOf(c));
    }

    @Test
    void newCardsAreNotTreatedAsOverdueAndComeAfterEqualReviews() {
        Flashcard n = fresh(limits, "new");
        Flashcard r = reviewed(limits, "review", 0);
        ReviewQueue q = ReviewQueue.build(lib, TODAY, null);
        assertEquals(0, q.priorityOf(n), "30 days since creation is not 30 days overdue");
        assertEquals(List.of(r, n), q.toOrderedList());
    }

    @Test
    void subjectFilterKeepsOnlyThatSubject() {
        Flashcard a = reviewed(series, "analysis", 0);
        reviewed(cond, "probability", 0);
        assertEquals(List.of(a), ReviewQueue.build(lib, TODAY, analysis).toOrderedList());
    }

    @Test
    void pollEmptiesTheQueueAndAddPutsACardBack() {
        Flashcard a = reviewed(series, "a", 3);
        Flashcard b = reviewed(series, "b", 1);
        ReviewQueue q = ReviewQueue.build(lib, TODAY, null);
        assertEquals(a, q.poll());
        q.add(a); // e.g. rated Again: it keeps its priority, so it is next again
        assertEquals(a, q.poll());
        assertEquals(b, q.poll());
        assertTrue(q.isEmpty());
        assertNull(q.poll());
    }

    @Test
    void toOrderedListDoesNotConsumeTheQueue() {
        reviewed(series, "a", 1);
        reviewed(series, "b", 2);
        ReviewQueue q = ReviewQueue.build(lib, TODAY, null);
        q.toOrderedList();
        assertEquals(2, q.size());
    }
}
