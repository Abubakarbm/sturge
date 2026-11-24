package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;

import java.time.LocalDate;

/**
 * The Leitner box system (Sebastian Leitner, 1972): cards move between five boxes,
 * and each box has a fixed review interval.
 *
 * <pre>
 *   box        1   2   3   4   5
 *   interval   1   2   4   8  16 days
 * </pre>
 *
 * Again sends a card back to box 1, Hard keeps it where it is, Good moves it up one box,
 * Easy moves it up two. It is simpler than SM-2 (no per-card ease), and exists mainly so
 * the {@link Scheduler} strategy has a second, genuinely different implementation.
 */
public class LeitnerScheduler implements Scheduler {

    public static final int BOXES = 5;
    private static final int[] INTERVALS = {1, 2, 4, 8, 16};

    @Override
    public String name() {
        return "Leitner";
    }

    @Override
    public ScheduleResult preview(Flashcard card, Rating rating, LocalDate today) {
        int box = switch (rating) {
            case AGAIN -> 1;
            case HARD -> card.getLeitnerBox();
            case GOOD -> card.getLeitnerBox() + 1;
            case EASY -> card.getLeitnerBox() + 2;
        };
        box = Math.max(1, Math.min(BOXES, box));
        int interval = intervalFor(box);
        int repetitions = rating.isLapse() ? 0 : card.getRepetitions() + 1;
        return new ScheduleResult(interval, card.getEaseFactor(), repetitions, box, today.plusDays(interval));
    }

    /** Days between reviews for a card in {@code box} (1-based). */
    public static int intervalFor(int box) {
        return INTERVALS[box - 1];
    }
}
