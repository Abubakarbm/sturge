package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;

import java.time.LocalDate;

/**
 * What a card's scheduling state would become after one review.
 *
 * <p>A scheduler computes one of these without touching the card. That separation
 * lets the app show "Good → 15 days" on a button before the user presses it, and lets
 * tests check the arithmetic without any side effects. Applying it is a separate step.
 *
 * @param intervalDays days until the next review
 * @param easeFactor   SM-2 ease after this review (unchanged by Leitner)
 * @param repetitions  successful reviews in a row (reset to 0 by Again)
 * @param leitnerBox   Leitner box, 1–5 (unchanged by SM-2)
 * @param dueDate      the date of the next review
 */
public record ScheduleResult(int intervalDays, double easeFactor, int repetitions,
                             int leitnerBox, LocalDate dueDate) {

    /** Writes this state into {@code card}. Only {@link Scheduler#review} calls it. */
    void applyTo(Flashcard card) {
        card.setIntervalDays(intervalDays);
        card.setEaseFactor(easeFactor);
        card.setRepetitions(repetitions);
        card.setLeitnerBox(leitnerBox);
        card.setDueDate(dueDate);
    }
}
