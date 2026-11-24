package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;

import java.time.LocalDate;

/**
 * SuperMemo 2 (Piotr Woźniak, 1987), the algorithm Anki is based on.
 *
 * <p>Each card has an <em>ease factor</em> EF (start 2.5) and a count of successful
 * reviews in a row. After a review with quality q (0–5, see {@link Rating}):
 * <ol>
 *   <li>q &lt; 3 (Again) is a lapse: the count restarts at 0, the card comes back
 *       tomorrow, and EF is left unchanged, as in Woźniak's original description.</li>
 *   <li>Otherwise EF' = EF + (0.1 − (5 − q)(0.08 + (5 − q)·0.02)), never below 1.3.
 *       That is −0.14 for Hard, ±0 for Good, +0.10 for Easy.</li>
 *   <li>The interval is 1 day after the 1st success, 6 days after the 2nd,
 *       and round(previous interval × EF') after that.</li>
 * </ol>
 *
 * <p>Design choice: the new interval uses the <em>updated</em> EF', so the answer just
 * given already shapes the next gap. An Easy stretches it, a Hard shortens it.
 */
public class SM2Scheduler implements Scheduler {

    public static final double MIN_EASE = 1.3;
    public static final int FIRST_INTERVAL = 1;
    public static final int SECOND_INTERVAL = 6;

    @Override
    public String name() {
        return "SM-2";
    }

    @Override
    public ScheduleResult preview(Flashcard card, Rating rating, LocalDate today) {
        if (rating.isLapse()) {
            return new ScheduleResult(FIRST_INTERVAL, card.getEaseFactor(), 0,
                    card.getLeitnerBox(), today.plusDays(FIRST_INTERVAL));
        }

        double ease = nextEase(card.getEaseFactor(), rating);
        int repetitions = card.getRepetitions() + 1;
        int interval = switch (repetitions) {
            case 1 -> FIRST_INTERVAL;
            case 2 -> SECOND_INTERVAL;
            default -> Scheduler.clamp(Math.round(Math.max(1, card.getIntervalDays()) * ease));
        };
        return new ScheduleResult(interval, ease, repetitions, card.getLeitnerBox(), today.plusDays(interval));
    }

    /** The SM-2 ease update for one successful review, floored at {@link #MIN_EASE}. */
    static double nextEase(double ease, Rating rating) {
        int d = 5 - rating.quality();
        double next = ease + (0.1 - d * (0.08 + d * 0.02));
        // Round to 2 decimals so 2.5 - 0.14 is exactly 2.36, not 2.3600000000000003.
        return Math.max(MIN_EASE, Math.round(next * 100) / 100.0);
    }
}
