package hu.bme.sturge.view;

import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;

import javax.swing.JComponent;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;

/**
 * One bar per review of a card: its height is the interval that review set, its label the
 * answer given. It makes spaced repetition visible: bars grow as the card is learned
 * (1, 6, 15, 38 days …) and drop back to 1 whenever the answer was Again.
 *
 * <p>Bars are scaled to the tallest one, so the shape (growth and drops) is what reads at
 * a glance; the exact number of days is printed on every bar. At most the last
 * {@link #MAX_BARS} reviews are shown, so bars never become too thin to read.
 */
public class IntervalChart extends JComponent {

    public static final int MAX_BARS = 12;
    private static final int HEIGHT = 170, TOP = 22, BOTTOM = 26, BAR_MAX = 44, GAP = 12;

    private List<ReviewLog> reviews = List.of();

    public IntervalChart() {
        setOpaque(false);
        setAlignmentX(LEFT_ALIGNMENT);
    }

    public void setReviews(List<ReviewLog> history) {
        int from = Math.max(0, history.size() - MAX_BARS);
        reviews = List.copyOf(history.subList(from, history.size()));
        repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(400, HEIGHT); }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, HEIGHT); }

    @Override
    protected void paintComponent(Graphics g) {
        if (reviews.isEmpty()) return;
        Graphics2D g2 = Theme.smooth(g);
        g2.setFont(Theme.sans(Theme.SMALL));
        FontMetrics fm = g2.getFontMetrics();

        int n = reviews.size();
        int plotH = HEIGHT - TOP - BOTTOM;
        int barW = Math.max(14, Math.min(BAR_MAX, (getWidth() - (n - 1) * GAP) / n));
        int max = reviews.stream().mapToInt(ReviewLog::intervalDays).max().orElse(1);

        g2.setColor(Theme.RULE);
        g2.fillRect(0, TOP + plotH, Math.min(getWidth(), n * (barW + GAP)), 1);

        for (int i = 0; i < n; i++) {
            ReviewLog r = reviews.get(i);
            // Every bar is at least 3 px tall, so a 1-day interval is visible next to a 300-day one.
            int h = Math.max(3, (int) Math.round((double) r.intervalDays() / max * plotH));
            int x = i * (barW + GAP), y = TOP + plotH - h;
            g2.setColor(r.rating() == Rating.AGAIN ? Theme.WARN : Theme.ACCENT);
            g2.fillRoundRect(x, y, barW, h, 4, 4);

            String days = r.intervalDays() + "d";
            g2.setColor(Theme.INK_2);
            g2.drawString(days, x + (barW - fm.stringWidth(days)) / 2, y - 5);

            String label = r.rating().label().substring(0, 1); // A, H, G, E: one letter fits any bar
            g2.setColor(r.rating() == Rating.AGAIN ? Theme.WARN : Theme.INK_3);
            g2.drawString(label, x + (barW - fm.stringWidth(label)) / 2, HEIGHT - 8);
        }
        g2.dispose();
    }
}
