package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Everything that turns deadlines into advice:
 * <ul>
 *   <li><b>Priority boost</b> (use case UC4, phase 3): topics with a near deadline are studied first.</li>
 *   <li><b>Workload estimate</b> (phase 5): hours of work per day for the coming weeks.</li>
 *   <li><b>Collision detection</b> (use case UC7, phase 5): deadlines bunched together, and days
 *       whose estimated work is over the student's daily limit.</li>
 * </ul>
 * All methods are static and take {@code today} as a parameter, so they are pure functions
 * of the library: easy to test with a fixed date, and nothing to keep in sync.
 */
public final class DeadlineAnalyzer {

    /** Deadlines further away than this give no boost. */
    public static final int BOOST_WINDOW_DAYS = 14;

    /** Two open deadlines at most this many days apart form a cluster. */
    public static final int MAX_GAP_DAYS = 2;

    /** A deadline's effort is spread over at most this many days before it. */
    public static final int PREP_DAYS = 7;

    /** Estimated time per card review. 30 seconds is a typical flashcard pace. */
    public static final double MINUTES_PER_REVIEW = 0.5;

    /** How far ahead warnings look. */
    public static final int HORIZON_DAYS = 30;

    private DeadlineAnalyzer() {
    }

    // ------------------------------------------------------------- priority boost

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

    // ---------------------------------------------------------------- workload

    /**
     * The days on which a deadline's effort is done: the {@link #PREP_DAYS} days before it,
     * but never before today. A deadline due today is worked on today.
     */
    static List<LocalDate> prepDays(Deadline d, LocalDate today) {
        LocalDate due = d.getDueDate();
        LocalDate start = due.minusDays(PREP_DAYS);
        if (start.isBefore(today)) start = today;
        List<LocalDate> days = new ArrayList<>();
        for (LocalDate day = start; day.isBefore(due); day = day.plusDays(1)) days.add(day);
        if (days.isEmpty()) days.add(today); // due today (or start == due)
        return days;
    }

    /**
     * Estimated hours of work for each of the next {@code days} days, starting today.
     *
     * <p>Two sources add up on each day:
     * <ol>
     *   <li>every open deadline's effort, spread evenly over its {@link #prepDays};</li>
     *   <li>the cards falling due that day, at {@link #MINUTES_PER_REVIEW} each. Overdue cards
     *       count today, because today is when they will be reviewed.</li>
     * </ol>
     * A {@code TreeMap} keeps the days in order and holds every day in the range, including
     * days with no work (0.0), so a calendar view can draw from it directly.
     */
    public static NavigableMap<LocalDate, Double> workload(StudyLibrary library, LocalDate today, int days) {
        LocalDate end = today.plusDays(days - 1);
        TreeMap<LocalDate, Double> hours = new TreeMap<>();
        for (LocalDate d = today; !d.isAfter(end); d = d.plusDays(1)) hours.put(d, 0.0);

        for (Deadline d : library.getDeadlines(today, end.plusDays(PREP_DAYS))) {
            if (d.isCompleted()) continue;
            List<LocalDate> prep = prepDays(d, today);
            double share = d.getEffortHours() / prep.size();
            for (LocalDate day : prep) hours.computeIfPresent(day, (k, v) -> v + share);
        }
        for (Flashcard c : library.getAllCards()) {
            LocalDate day = c.getDueDate().isBefore(today) ? today : c.getDueDate();
            hours.computeIfPresent(day, (k, v) -> v + MINUTES_PER_REVIEW / 60);
        }
        return hours;
    }

    /**
     * How many cards fall due on each of the next {@code days} days (overdue ones count
     * today), using the same rule as {@link #workload}. The heatmap shows it in its tooltip.
     */
    public static NavigableMap<LocalDate, Integer> cardsDue(StudyLibrary library, LocalDate today, int days) {
        TreeMap<LocalDate, Integer> counts = new TreeMap<>();
        for (int i = 0; i < days; i++) counts.put(today.plusDays(i), 0);
        for (Flashcard c : library.getAllCards()) {
            LocalDate day = c.getDueDate().isBefore(today) ? today : c.getDueDate();
            counts.computeIfPresent(day, (k, v) -> v + 1);
        }
        return counts;
    }

    // ------------------------------------------------------------- collisions

    /**
     * All workload warnings in the next {@link #HORIZON_DAYS} days: clusters first, then
     * overloaded stretches, each in date order. An empty list means nothing to worry about.
     */
    public static List<Conflict> findConflicts(StudyLibrary library, LocalDate today, double dailyLimit) {
        List<Conflict> conflicts = new ArrayList<>(clusters(library, today));
        conflicts.addAll(overloads(library, today, dailyLimit));
        return conflicts;
    }

    /**
     * Groups open deadlines whose due dates are at most {@link #MAX_GAP_DAYS} apart. The groups
     * chain: deadlines on days 2, 4 and 5 form one cluster, because each is close to the next.
     * One pass over the calendar suffices because the library returns deadlines in date order.
     */
    static List<Conflict> clusters(StudyLibrary library, LocalDate today) {
        List<Conflict> found = new ArrayList<>();
        List<Deadline> run = new ArrayList<>();
        for (Deadline d : library.getDeadlines(today, today.plusDays(HORIZON_DAYS))) {
            if (d.isCompleted()) continue;
            if (!run.isEmpty() && gap(run.get(run.size() - 1), d) > MAX_GAP_DAYS) {
                closeCluster(run, found);
            }
            run.add(d);
        }
        closeCluster(run, found);
        return found;
    }

    private static long gap(Deadline a, Deadline b) {
        return ChronoUnit.DAYS.between(a.getDueDate(), b.getDueDate());
    }

    private static void closeCluster(List<Deadline> run, List<Conflict> found) {
        if (run.size() >= 2) {
            found.add(new Conflict(Conflict.Kind.CLUSTER, run.get(0).getDueDate(),
                    run.get(run.size() - 1).getDueDate(), run, 0));
        }
        run.clear();
    }

    /**
     * Finds stretches of consecutive days whose estimated work is over {@code dailyLimit}.
     * Neighbouring overloaded days are reported as one warning, with the heaviest day's hours,
     * so a busy week reads as one problem rather than seven.
     */
    static List<Conflict> overloads(StudyLibrary library, LocalDate today, double dailyLimit) {
        NavigableMap<LocalDate, Double> load = workload(library, today, HORIZON_DAYS);
        List<Conflict> found = new ArrayList<>();
        LocalDate from = null, to = null;
        double peak = 0;
        for (Map.Entry<LocalDate, Double> e : load.entrySet()) {
            if (e.getValue() > dailyLimit + 1e-9) {
                if (from == null) from = e.getKey();
                to = e.getKey();
                peak = Math.max(peak, e.getValue());
            } else if (from != null) {
                found.add(overload(library, today, from, to, peak));
                from = null;
                peak = 0;
            }
        }
        if (from != null) found.add(overload(library, today, from, to, peak));
        return found;
    }

    /** The deadlines whose preparation falls on any day of the stretch. */
    private static Conflict overload(StudyLibrary library, LocalDate today, LocalDate from, LocalDate to,
                                     double peak) {
        Set<Deadline> involved = new LinkedHashSet<>();
        for (Deadline d : library.getDeadlines(today, to.plusDays(PREP_DAYS))) {
            if (d.isCompleted()) continue;
            for (LocalDate day : prepDays(d, today)) {
                if (!day.isBefore(from) && !day.isAfter(to)) {
                    involved.add(d);
                    break;
                }
            }
        }
        return new Conflict(Conflict.Kind.OVERLOAD, from, to, new ArrayList<>(involved), peak);
    }
}
