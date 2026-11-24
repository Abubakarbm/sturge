package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SM-2 arithmetic, checked against hand-computed values.
 * "Today" is fixed, so every expected date is exact and the tests never depend on the clock.
 */
class SM2SchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private static final double EPS = 1e-9;

    private final SM2Scheduler sm2 = new SM2Scheduler();
    private Flashcard card;

    @BeforeEach
    void setUp() {
        card = new Topic("Power series").addCard("Radius of convergence?", "1 / limsup |a_n|^(1/n)");
    }

    @Test
    void goodAnswersGiveIntervalsOneThenSixThenSixTimesEase() {
        assertEquals(1, sm2.review(card, Rating.GOOD, TODAY).intervalDays());
        assertEquals(6, sm2.review(card, Rating.GOOD, TODAY).intervalDays());
        assertEquals(15, sm2.review(card, Rating.GOOD, TODAY).intervalDays(), "round(6 × 2.5)");
        assertEquals(38, sm2.review(card, Rating.GOOD, TODAY).intervalDays(), "round(15 × 2.5)");
    }

    /** One row per rating: starting ease 2.5, the ease after one successful review. */
    @ParameterizedTest(name = "{0}: 2.5 -> {1}")
    @CsvSource({
            "HARD, 2.36",
            "GOOD, 2.50",
            "EASY, 2.60"
    })
    void easeChangesByTheSm2Formula(Rating rating, double expectedEase) {
        assertEquals(expectedEase, sm2.preview(card, rating, TODAY).easeFactor(), EPS);
    }

    @Test
    void easeNeverFallsBelowOnePointThree() {
        for (int i = 0; i < 20; i++) sm2.review(card, Rating.HARD, TODAY);
        assertEquals(SM2Scheduler.MIN_EASE, card.getEaseFactor(), EPS);
    }

    @Test
    void againRestartsTheCardButKeepsItsEase() {
        sm2.review(card, Rating.EASY, TODAY);
        sm2.review(card, Rating.EASY, TODAY);
        sm2.review(card, Rating.EASY, TODAY);
        double easeBefore = card.getEaseFactor();

        ScheduleResult r = sm2.review(card, Rating.AGAIN, TODAY);

        assertEquals(1, r.intervalDays());
        assertEquals(0, card.getRepetitions());
        assertEquals(easeBefore, card.getEaseFactor(), EPS);
        assertEquals(1, sm2.review(card, Rating.GOOD, TODAY).intervalDays(), "relearning starts at 1 day again");
    }

    @Test
    void theNewEaseAlreadyShapesTheThirdInterval() {
        sm2.review(card, Rating.GOOD, TODAY);
        sm2.review(card, Rating.GOOD, TODAY);
        assertEquals(14, sm2.preview(card, Rating.HARD, TODAY).intervalDays(), "round(6 × 2.36)");
        assertEquals(16, sm2.preview(card, Rating.EASY, TODAY).intervalDays(), "round(6 × 2.6)");
    }

    @Test
    void dueDateIsTodayPlusTheInterval() {
        sm2.review(card, Rating.GOOD, TODAY);
        ScheduleResult r = sm2.review(card, Rating.GOOD, TODAY);
        assertEquals(TODAY.plusDays(6), r.dueDate());
        assertEquals(TODAY.plusDays(6), card.getDueDate());
    }

    @Test
    void previewChangesNothing() {
        sm2.preview(card, Rating.EASY, TODAY);
        assertEquals(0, card.getRepetitions());
        assertEquals(Flashcard.DEFAULT_EASE, card.getEaseFactor(), EPS);
        assertTrue(card.isNew(), "no review was logged");
    }

    @Test
    void reviewAppendsOneLogEntry() {
        sm2.review(card, Rating.HARD, TODAY);
        assertEquals(1, card.getHistory().size());
        assertEquals(Rating.HARD, card.getHistory().get(0).rating());
        assertEquals(TODAY, card.getHistory().get(0).date());
    }

    @Test
    void intervalsAreCappedAtOneHundredYears() {
        card.setRepetitions(10);
        card.setIntervalDays(30_000);
        card.setEaseFactor(3.0);
        assertEquals(Scheduler.MAX_INTERVAL_DAYS, sm2.preview(card, Rating.EASY, TODAY).intervalDays());
    }
}
