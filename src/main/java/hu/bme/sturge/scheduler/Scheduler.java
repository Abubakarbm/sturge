package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.SchedulerType;

import java.time.LocalDate;

/**
 * A spaced-repetition algorithm: given a card and how well it was recalled,
 * decide when it should be seen again.
 *
 * <p>This is the <b>Strategy pattern</b>. The rest of the app holds a {@code Scheduler}
 * and calls {@link #review}; it never knows whether SM-2 or Leitner is behind it, so
 * switching algorithms is one assignment and needs no {@code if} anywhere else.
 *
 * <p>Each implementation writes only {@link #preview}, a pure calculation. The
 * {@link #review} default method does the part every algorithm shares: apply the
 * result and log the review. An algorithm therefore cannot forget to log.
 *
 * <p>{@code today} is a parameter, never {@code LocalDate.now()} inside: the same
 * inputs always give the same answer, which is what makes the tests exact.
 */
public interface Scheduler {

    /** Longest interval any scheduler hands out: 100 years, like Anki's cap. */
    int MAX_INTERVAL_DAYS = 36_500;

    /** Short name for menus and the status line, e.g. "SM-2". */
    String name();

    /** What would happen if {@code card} were rated {@code rating} on {@code today}. Changes nothing. */
    ScheduleResult preview(Flashcard card, Rating rating, LocalDate today);

    /** Rates {@code card}: updates its schedule and appends a {@link ReviewLog} to its history. */
    default ScheduleResult review(Flashcard card, Rating rating, LocalDate today) {
        ScheduleResult result = preview(card, rating, today);
        result.applyTo(card);
        card.addReview(new ReviewLog(today, rating, result.intervalDays(), result.easeFactor()));
        return result;
    }

    /**
     * The algorithm for a saved choice. A {@code switch} over an enum with no default:
     * if a third algorithm is added to {@link SchedulerType}, this stops compiling until
     * it is handled here too.
     */
    static Scheduler of(SchedulerType type) {
        return switch (type) {
            case SM2 -> new SM2Scheduler();
            case LEITNER -> new LeitnerScheduler();
        };
    }

    /** Clamps an interval to 1 … {@link #MAX_INTERVAL_DAYS}. */
    static int clamp(long days) {
        return (int) Math.max(1, Math.min(MAX_INTERVAL_DAYS, days));
    }
}
