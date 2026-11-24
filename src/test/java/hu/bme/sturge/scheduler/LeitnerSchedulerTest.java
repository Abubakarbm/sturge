package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.SchedulerType;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class LeitnerSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);

    private final LeitnerScheduler leitner = new LeitnerScheduler();
    private Flashcard card;

    @BeforeEach
    void setUp() {
        card = new Topic("Serialization").addCard("What is serialVersionUID for?", "Version check on deserialisation");
    }

    @Test
    void goodMovesUpOneBoxAndUsesThatBoxsInterval() {
        assertEquals(2, leitner.review(card, Rating.GOOD, TODAY).intervalDays());
        assertEquals(2, card.getLeitnerBox());
        assertEquals(4, leitner.review(card, Rating.GOOD, TODAY).intervalDays());
        assertEquals(3, card.getLeitnerBox());
    }

    @Test
    void easySkipsABoxAndHardStays() {
        leitner.review(card, Rating.EASY, TODAY);
        assertEquals(3, card.getLeitnerBox());
        leitner.review(card, Rating.HARD, TODAY);
        assertEquals(3, card.getLeitnerBox());
    }

    @Test
    void againSendsTheCardBackToBoxOne() {
        card.setLeitnerBox(4);
        ScheduleResult r = leitner.review(card, Rating.AGAIN, TODAY);
        assertEquals(1, card.getLeitnerBox());
        assertEquals(1, r.intervalDays());
    }

    @Test
    void boxFiveIsTheTop() {
        card.setLeitnerBox(5);
        assertEquals(5, leitner.preview(card, Rating.EASY, TODAY).leitnerBox());
        assertEquals(16, leitner.preview(card, Rating.EASY, TODAY).intervalDays());
    }

    @Test
    void leitnerLeavesTheSm2EaseAlone() {
        card.setEaseFactor(2.1);
        leitner.review(card, Rating.EASY, TODAY);
        assertEquals(2.1, card.getEaseFactor(), 1e-9);
    }

    @Test
    void eachSchedulerTypeCreatesItsAlgorithm() {
        assertInstanceOf(SM2Scheduler.class, Scheduler.of(SchedulerType.SM2));
        assertInstanceOf(LeitnerScheduler.class, Scheduler.of(SchedulerType.LEITNER));
    }
}
