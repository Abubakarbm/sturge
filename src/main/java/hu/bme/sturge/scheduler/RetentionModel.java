package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.ReviewLog;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.NavigableMap;
import java.util.OptionalDouble;
import java.util.TreeMap;

/**
 * Estimates how likely the student is to recall a card on a given day.
 *
 * <p>The model is the classic forgetting curve: recall falls exponentially with the time
 * since the last review. One assumption fixes its speed per card: <b>recall is 90 % on the
 * day the card falls due</b>. Spaced-repetition schedulers choose intervals to hit roughly
 * that level (Anki's default "desired retention" is 90 %). Solving e^(−I/S) = 0.9 for the
 * stability S and substituting gives a formula with no constants left to guess:
 *
 * <pre>
 *   R(t) = 0.9 ^ (t / I)      t = days since the last review, I = the interval it set
 * </pre>
 *
 * So recall is 100 % right after a review, 90 % on the due day, 81 % one interval later.
 * A card with a long interval fades slowly; a card just failed (interval 1) fades fast.
 *
 * <p>It is an estimate for a chart, not a measurement. Its strength is that it is simple,
 * follows from one stated assumption, and is fully unit-tested.
 */
public final class RetentionModel {

    /** Recall assumed on the day a card falls due. */
    public static final double AT_DUE = 0.9;

    private RetentionModel() {
    }

    /** Estimated recall of {@code card} on {@code day}; empty if it was never reviewed. */
    public static OptionalDouble retention(Flashcard card, LocalDate day) {
        List<ReviewLog> history = card.getHistory();
        if (history.isEmpty()) return OptionalDouble.empty();
        ReviewLog last = history.get(history.size() - 1);
        long elapsed = Math.max(0, ChronoUnit.DAYS.between(last.date(), day));
        int interval = Math.max(1, last.intervalDays());
        return OptionalDouble.of(Math.pow(AT_DUE, (double) elapsed / interval));
    }

    /** Average estimated recall over the reviewed cards among {@code cards}; empty if there are none. */
    public static OptionalDouble average(Collection<Flashcard> cards, LocalDate day) {
        return cards.stream()
                .map(c -> retention(c, day))
                .filter(OptionalDouble::isPresent)
                .mapToDouble(OptionalDouble::getAsDouble)
                .average();
    }

    /**
     * Average recall for each of the next {@code days} days, starting today, <em>if no more
     * reviews happen</em>. That is the honest question a forecast can answer: "what would I
     * still know if I stopped now?" An empty map means no card has been reviewed yet.
     */
    public static NavigableMap<LocalDate, Double> forecast(Collection<Flashcard> cards, LocalDate today, int days) {
        TreeMap<LocalDate, Double> out = new TreeMap<>();
        for (int i = 0; i < days; i++) {
            LocalDate day = today.plusDays(i);
            average(cards, day).ifPresent(r -> out.put(day, r));
        }
        return out;
    }

    /** Cards reviewed at least once: the ones the forecast is about. */
    public static long learned(Collection<Flashcard> cards) {
        return cards.stream().filter(c -> !c.isNew()).count();
    }
}
