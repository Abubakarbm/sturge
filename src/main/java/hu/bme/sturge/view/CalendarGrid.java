package hu.bme.sturge.view;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * The arithmetic behind the heatmap, kept apart from the painting so it can be unit-tested:
 * which row and column a date goes in, and which colour level a number of hours gets.
 *
 * <p>The grid is a calendar: one column per weekday, Monday first (the European convention),
 * one row per week. The first row starts on the Monday of the first day's week, so the first
 * day may not sit in the first column.
 */
public final class CalendarGrid {

    /** Colour levels: 0 = no work, 1–4 = up to the limit in quarters, {@link #OVER} = above it. */
    public static final int OVER = 5;

    private final LocalDate first;
    private final LocalDate last;
    private final LocalDate gridStart;

    public CalendarGrid(LocalDate first, int days) {
        if (days < 1) throw new IllegalArgumentException("The grid needs at least one day");
        this.first = first;
        this.last = first.plusDays(days - 1);
        this.gridStart = first.minusDays(first.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue());
    }

    /** 0 for Monday … 6 for Sunday. */
    public int column(LocalDate day) {
        return day.getDayOfWeek().getValue() - 1;
    }

    public int row(LocalDate day) {
        return (int) (ChronoUnit.DAYS.between(gridStart, day) / 7);
    }

    public int rows() {
        return row(last) + 1;
    }

    /** The date shown in a cell, or {@code null} for the blank cells before the first or after the last day. */
    public LocalDate dateAt(int row, int column) {
        LocalDate d = gridStart.plusDays(row * 7L + column);
        return d.isBefore(first) || d.isAfter(last) ? null : d;
    }

    /**
     * The colour level for a day's hours, measured against the daily limit: four even steps
     * up to the limit, then a separate level for anything over it. Tying the scale to the
     * student's own limit means a dark cell always means "a full day", whatever the limit is.
     */
    public static int level(double hours, double limit) {
        if (hours <= 0) return 0;
        double ratio = hours / limit;
        if (ratio > 1 + 1e-9) return OVER;
        return 1 + Math.min(3, (int) (ratio * 4));
    }
}
