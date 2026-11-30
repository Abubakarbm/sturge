package hu.bme.sturge.view;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NavigableMap;

/**
 * A line chart of estimated recall over the coming days, drawn with Graphics2D.
 *
 * <p>Everything is placed by two small functions, {@link #x(int)} and {@link #y(double)}, which
 * turn a day index and a recall value into pixels inside the plot area. Every element (grid
 * lines, the line, the target, the hover marker) goes through them, so they always agree.
 *
 * <p>Read the y axis as "share of learned cards you would still recall", from 0 to 100 %.
 */
public class RetentionChart extends JComponent {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    // Margins around the plot area: room for the y labels on the left and the dates below.
    private static final int LEFT = 44, RIGHT = 16, TOP = 12, BOTTOM = 28;

    private List<LocalDate> days = List.of();
    private List<Double> values = List.of();
    private int hover = -1;

    public RetentionChart() {
        setOpaque(false);
        MouseAdapter tracker = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { setHover(indexAt(e.getX())); }
            @Override public void mouseExited(MouseEvent e) { setHover(-1); }
        };
        addMouseListener(tracker);
        addMouseMotionListener(tracker);
    }

    /** One value (0–1) per consecutive day; an empty map shows the empty state. */
    public void setForecast(NavigableMap<LocalDate, Double> forecast) {
        days = new ArrayList<>(forecast.keySet());
        values = new ArrayList<>(forecast.values());
        hover = -1;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(600, 220);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 220);
    }

    // ------------------------------------------------------------ geometry

    private int plotW() { return getWidth() - LEFT - RIGHT; }
    private int plotH() { return getHeight() - TOP - BOTTOM; }

    /** Day index → x pixel. The first day sits on the left edge, the last on the right. */
    private double x(int i) {
        return LEFT + (days.size() <= 1 ? 0 : (double) i / (days.size() - 1) * plotW());
    }

    /** Recall (0–1) → y pixel. 1.0 is the top of the plot, 0 the bottom. */
    private double y(double v) {
        return TOP + (1 - v) * plotH();
    }

    private int indexAt(int px) {
        if (days.isEmpty()) return -1;
        double t = (px - LEFT) / (double) Math.max(1, plotW());
        return (int) Math.round(Math.max(0, Math.min(1, t)) * (days.size() - 1));
    }

    private void setHover(int i) {
        if (i != hover) {
            hover = i;
            repaint();
        }
    }

    // --------------------------------------------------------------- paint

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        g2.setFont(Theme.sans(Theme.SMALL));
        FontMetrics fm = g2.getFontMetrics();

        // Horizontal grid lines with their labels: 0, 25, 50, 75, 100 %.
        for (int p = 0; p <= 100; p += 25) {
            int gy = (int) Math.round(y(p / 100.0));
            g2.setColor(Theme.RULE);
            g2.fillRect(LEFT, gy, plotW(), 1);
            g2.setColor(Theme.INK_3);
            String label = p + "%";
            g2.drawString(label, LEFT - 10 - fm.stringWidth(label), gy + fm.getAscent() / 2 - 1);
        }

        if (values.isEmpty()) {
            g2.setColor(Theme.INK_2);
            g2.setFont(Theme.sans(Theme.BODY));
            String msg = "Review some cards and their forecast appears here.";
            g2.drawString(msg, LEFT + (plotW() - g2.getFontMetrics().stringWidth(msg)) / 2, (int) y(0.5));
            g2.dispose();
            return;
        }

        // The 90 % line: where every card is on its due day. A dashed rule, labelled at the right.
        int ty = (int) Math.round(y(0.9));
        g2.setColor(Theme.INK_3);
        g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
        g2.drawLine(LEFT, ty, LEFT + plotW(), ty);
        g2.setStroke(new BasicStroke(1f));
        String target = "at due date: 90%";
        g2.drawString(target, LEFT + plotW() - fm.stringWidth(target), ty - 5);

        // The forecast: a soft area under the line, then the line itself.
        Path2D line = new Path2D.Double();
        Path2D area = new Path2D.Double();
        area.moveTo(x(0), y(0));
        for (int i = 0; i < values.size(); i++) {
            double px = x(i), py = y(values.get(i));
            if (i == 0) line.moveTo(px, py);
            else line.lineTo(px, py);
            area.lineTo(px, py);
        }
        area.lineTo(x(values.size() - 1), y(0));
        area.closePath();
        g2.setColor(Theme.mix(Theme.PAPER, Theme.ACCENT, 0.10));
        g2.fill(area);
        g2.setColor(Theme.ACCENT);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(line);
        g2.setStroke(new BasicStroke(1f));

        // Date labels: the first day, every 7th, and the last, never overlapping.
        g2.setColor(Theme.INK_3);
        int lastRight = Integer.MIN_VALUE;
        for (int i = 0; i < days.size(); i++) {
            boolean show = i == 0 || i % 7 == 0 || i == days.size() - 1;
            if (!show) continue;
            String s = i == 0 ? "today" : DAY.format(days.get(i));
            int w = fm.stringWidth(s);
            int lx = (int) Math.round(x(i)) - (i == days.size() - 1 ? w : i == 0 ? 0 : w / 2);
            if (lx < lastRight + 12) continue;
            g2.drawString(s, lx, getHeight() - 8);
            lastRight = lx + w;
        }

        if (hover >= 0) paintHover(g2, fm);
        g2.dispose();
    }

    /** A vertical rule, a dot on the line, and the day's value in a small label. */
    private void paintHover(Graphics2D g2, FontMetrics fm) {
        double hx = x(hover), hy = y(values.get(hover));
        g2.setColor(Theme.INK_3);
        g2.drawLine((int) hx, TOP, (int) hx, TOP + plotH());
        g2.setColor(Theme.PAPER);
        g2.fillOval((int) hx - 5, (int) hy - 5, 10, 10);
        g2.setColor(Theme.ACCENT);
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval((int) hx - 5, (int) hy - 5, 10, 10);

        String text = LONG.format(days.get(hover)) + "   " + Math.round(values.get(hover) * 100) + "%";
        int w = fm.stringWidth(text) + 16, h = 24;
        int bx = (int) Math.min(Math.max(LEFT, hx - w / 2.0), LEFT + plotW() - w);
        int by = (int) Math.max(TOP, hy - h - 12);
        g2.setColor(Theme.INK);
        g2.fillRoundRect(bx, by, w, h, 6, 6);
        g2.setColor(Theme.PAPER);
        g2.drawString(text, bx + 8, by + 16);
    }
}
