package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.StudyLibrary;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Turns upcoming deadlines into extra priority for the topics they cover.
 *
 * <p>Phase 3 needs only the boost (use case UC4). Phase 5 adds workload collision
 * detection (UC7) to this same class, since both answer "how do deadlines affect
 * what I should study?".
 */
public final class DeadlineAnalyzer {

    /** Deadlines further away than this give no boost. */
    public static final int BOOST_WINDOW_DAYS = 14;

    private DeadlineAnalyzer() {
    }

    /**
     * Boost for a topic whose nearest open deadline is {@code daysUntil} days away:
     * 15 on the day itself, falling by one per day to 1 at two weeks, 0 beyond or after it.
     * A straight line is easy to explain and to test; nothing here needs to be cleverer.
     */
    public static int boost(long daysUntil) {
        if (daysUntil < 0 || daysUntil > BOOST_WINDOW_DAYS) return 0;
        return (int) (BOOST_WINDOW_DAYS + 1 - daysUntil);
    }

    /**
     * The boost for every topic that has one, keyed by topic id. When two deadlines cover
     * the same topic the nearer one counts. Computed once per queue build, so ranking
     * a card is a single map lookup instead of a scan over every deadline.
     */
    public static Map<UUID, Integer> boostByTopic(StudyLibrary library, LocalDate today) {
        Map<UUID, Integer> boosts = new HashMap<>();
        for (Deadline d : library.getDeadlines(today, today.plusDays(BOOST_WINDOW_DAYS))) {
            if (d.isCompleted()) continue;
            int b = boost(d.daysUntilDue(today));
            for (UUID topic : d.getTopicIds()) {
                boosts.merge(topic, b, Math::max);
            }
        }
        return boosts;
    }
}
