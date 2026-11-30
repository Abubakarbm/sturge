package hu.bme.sturge.view;

import hu.bme.sturge.model.Deadline;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The next 30 days as a calendar, each day shaded by its estimated hours of work.
 *
 * <p>Reading it: the darker the green, the fuller the day, measured against the student's
 * own daily limit; rust means over the limit. A small ink dot marks a day with a deadline,
 * and today has an outline. Hovering a day shows its numbers in a tooltip.
 *
 * <p>All placement comes from {@link CalendarGrid} (row and column of a date, colour level
 * of a number of hours), which is unit-tested; this class only paints.
 */
public class WorkloadHeatmap extends JComponent {

    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final String[] WEEKDAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static final int CELL = 40, GAP = 5, HEAD = 22, LEGEND = 40;

    private NavigableMap<LocalDate, Double> hours = new TreeMap<>();
    private Map<LocalDate, Integer> cards = Map.of();
    private Map<LocalDate, List<Deadline>> deadlines = Map.of();
    private double limit = 4;
    private CalendarGrid grid;

    public WorkloadHeatmap() {
        setOpaque(false);
        setToolTipText(""); // registers with the tooltip manager; the text comes from getToolTipText(event)
    }

    public void setData(NavigableMap<LocalDate, Double> hours, Map<LocalDate, Integer> cards,
                        Map<LocalDate, List<Deadline>> deadlines, double limit) {
        this.hours = hours;
        this.cards = cards;
        this.deadlines = deadlines;
        this.limit = limit;
        this.grid = hours.isEmpty() ? null : new CalendarGrid(hours.firstKey(), hours.size());
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int rows = grid == null ? 5 : grid.rows();
        return new Dimension(7 * CELL + 6 * GAP, HEAD + rows * (CELL + GAP) + LEGEND);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    /** The colour for each level: paper-tinted for none, four greens, then rust. */
    static Color colour(int level) {
        return switch (level) {
            case 0 -> Theme.mix(Theme.PAPER, Theme.RULE, 0.6);
            case CalendarGrid.OVER -> Theme.WARN;
            default -> Theme.mix(Theme.ACCENT_SOFT, Theme.ACCENT, (level - 1) / 3.0);
        };
    }

    private int cellX(int column) { return column * (CELL + GAP); }
    private int cellY(int row) { return HEAD + row * (CELL + GAP); }

    @Override
    protected void paintComponent(Graphics g) {
        if (grid == null) return;
        Graphics2D g2 = Theme.smooth(g);
        g2.setFont(Theme.sans(Theme.SMALL));
        FontMetrics fm = g2.getFontMetrics();

        g2.setColor(Theme.INK_3);
        for (int c = 0; c < 7; c++) {
            g2.drawString(WEEKDAYS[c], cellX(c) + (CELL - fm.stringWidth(WEEKDAYS[c])) / 2, HEAD - 8);
        }

        LocalDate today = hours.firstKey();
        for (Map.Entry<LocalDate, Double> e : hours.entrySet()) {
            LocalDate day = e.getKey();
            int x = cellX(grid.column(day)), y = cellY(grid.row(day));
            int level = CalendarGrid.level(e.getValue(), limit);
            Color fill = colour(level);
            g2.setColor(fill);
            g2.fillRoundRect(x, y, CELL, CELL, 7, 7);

            if (day.equals(today)) {
                g2.setColor(Theme.INK);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(x, y, CELL - 1, CELL - 1, 7, 7);
                g2.setStroke(new BasicStroke(1f));
            }

            // Day number: dark on light cells, paper on the dark ones, so it stays readable.
            boolean dark = level >= 3;
            g2.setColor(dark ? Theme.PAPER : Theme.INK_2);
            String n = String.valueOf(day.getDayOfMonth());
            g2.drawString(n, x + 6, y + fm.getAscent() + 4);

            if (deadlines.containsKey(day)) {
                g2.setColor(dark ? Theme.PAPER : Theme.INK);
                g2.fillOval(x + CELL - 11, y + CELL - 11, 6, 6);
            }
        }

        paintLegend(g2, fm, cellY(grid.rows()) + 8);
        g2.dispose();
    }

    /** "Less ■■■■■ More   ■ over your limit   • deadline". */
    private void paintLegend(Graphics2D g2, FontMetrics fm, int y) {
        int x = 0, s = 12, base = y + s - 2;
        g2.setColor(Theme.INK_3);
        g2.drawString("less", x, base);
        x += fm.stringWidth("less") + 6;
        for (int level = 0; level <= 4; level++) {
            g2.setColor(colour(level));
            g2.fillRoundRect(x, y, s, s, 3, 3);
            x += s + 3;
        }
        g2.setColor(Theme.INK_3);
        g2.drawString("more", x + 3, base);
        x += fm.stringWidth("more") + 16;
        g2.setColor(colour(CalendarGrid.OVER));
        g2.fillRoundRect(x, y, s, s, 3, 3);
        g2.setColor(Theme.INK_3);
        String over = "over limit";
        g2.drawString(over, x + s + 5, base);
        x += s + 5 + fm.stringWidth(over) + 16;
        g2.setColor(Theme.INK);
        g2.fillOval(x, y + 3, 6, 6);
        g2.setColor(Theme.INK_3);
        g2.drawString("deadline", x + 11, base);
    }

    /** "Thu 3 Dec · about 2.4 h · 12 cards · due: Homework 3". */
    @Override
    public String getToolTipText(MouseEvent e) {
        if (grid == null) return null;
        int column = e.getX() / (CELL + GAP);
        int row = (e.getY() - HEAD) / (CELL + GAP);
        if (e.getY() < HEAD || column > 6 || row >= grid.rows()) return null;
        LocalDate day = grid.dateAt(row, column);
        if (day == null || !hours.containsKey(day)) return null;
        StringBuilder sb = new StringBuilder(LONG.format(day));
        sb.append(String.format(Locale.ROOT, "  ·  about %.1f h", hours.get(day)));
        int n = cards.getOrDefault(day, 0);
        if (n > 0) sb.append("  ·  ").append(n).append(n == 1 ? " card" : " cards");
        List<Deadline> due = deadlines.get(day);
        if (due != null) {
            sb.append("  ·  due: ").append(due.stream().map(Deadline::getName).collect(Collectors.joining(", ")));
        }
        return sb.toString();
    }
}
