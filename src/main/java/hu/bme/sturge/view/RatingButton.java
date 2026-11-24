package hu.bme.sturge.view;

import hu.bme.sturge.model.Rating;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * One of the four answer buttons: the rating's name, the interval it would give
 * ("14 days"), and its keyboard key in the corner.
 *
 * <p>Showing the interval on the button is what makes spaced repetition understandable:
 * the student sees that "Easy" means "not for two weeks" before choosing it.
 *
 * <p>Good is drawn filled, as the expected answer; the other three are outlined.
 * It is not focusable, so Space and 1–4 always reach the study screen's key bindings
 * instead of pressing whichever button last had focus.
 */
public class RatingButton extends JComponent {

    private final Rating rating;
    private final boolean primary;
    private String interval = "";
    private boolean hover;

    public RatingButton(Rating rating, Runnable onPress) {
        this.rating = rating;
        this.primary = rating == Rating.GOOD;
        setFocusable(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(rating.label() + " (key " + key() + ")");
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { onPress.run(); }
        });
    }

    /** The keyboard key for this rating: 1 Again, 2 Hard, 3 Good, 4 Easy. */
    public int key() {
        return rating.ordinal() + 1;
    }

    public void setIntervalDays(int days) {
        interval = days == 1 ? "1 day" : days + " days";
        repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(140, 60); }
    @Override public Dimension getMaximumSize() { return new Dimension(180, 60); }
    @Override public Dimension getMinimumSize() { return new Dimension(96, 60); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        int w = getWidth(), h = getHeight();
        Color ink = primary ? Theme.PAPER : Theme.INK;
        Color quiet = primary ? new Color(0xD8D5CD) : Theme.INK_2;

        if (primary) {
            g2.setColor(hover ? new Color(0x34322E) : Theme.INK);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
        } else {
            g2.setColor(hover ? Theme.HOVER : Theme.FIELD);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g2.setColor(Theme.FIELD_EDGE);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
        }

        g2.setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.BODY));
        g2.setColor(rating == Rating.AGAIN ? Theme.WARN : ink);
        g2.drawString(rating.label(), 14, 25);

        g2.setFont(Theme.sans(Theme.SMALL));
        g2.setColor(quiet);
        g2.drawString(interval, 14, 44);

        String k = String.valueOf(key());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(k, w - 14 - fm.stringWidth(k), 25);
        g2.dispose();
    }
}
