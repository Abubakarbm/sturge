package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Deadline;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * One workload warning found by {@link DeadlineAnalyzer#findConflicts}.
 *
 * @param kind      {@link Kind#CLUSTER}: deadlines too close together;
 *                  {@link Kind#OVERLOAD}: days whose estimated work is over the daily limit
 * @param from      the first day concerned
 * @param to        the last day concerned (same as {@code from} for a single day)
 * @param deadlines the deadlines involved, in date order
 * @param hours     for an overload, the heaviest day's estimated hours; 0 for a cluster
 */
public record Conflict(Kind kind, LocalDate from, LocalDate to, List<Deadline> deadlines, double hours) {

    public enum Kind { CLUSTER, OVERLOAD }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    public Conflict {
        deadlines = List.copyOf(deadlines); // records are immutable; so is the list they hold
    }

    public boolean involves(Deadline d) {
        return deadlines.contains(d);
    }

    /** One readable sentence, e.g. "Homework 3 and Midterm are due within 2 days (Thu 3 Dec – Sat 5 Dec)." */
    public String describe(double dailyLimit) {
        String range = from.equals(to) ? DAY.format(from) : DAY.format(from) + " – " + DAY.format(to);
        if (kind == Kind.CLUSTER) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(from, to);
            String when = days == 0 ? "on the same day" : "within " + days + (days == 1 ? " day" : " days");
            return names() + " are due " + when + " (" + range + ").";
        }
        return String.format(Locale.ROOT, "%s: about %.1f h of work a day, over your %s h limit. Due: %s.",
                range, hours, trim(dailyLimit), names());
    }

    private String names() {
        List<String> n = deadlines.stream().map(Deadline::getName).collect(Collectors.toList());
        if (n.size() == 1) return n.get(0);
        return String.join(", ", n.subList(0, n.size() - 1)) + " and " + n.get(n.size() - 1);
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
