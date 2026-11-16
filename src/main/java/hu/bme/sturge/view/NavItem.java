package hu.bme.sturge.view;

import javax.swing.JComponent;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * One row of sidebar navigation: a word, and optionally a count on the right.
 * No icons: five plain words are faster to scan than five pictograms that need learning.
 */
public class NavItem extends JComponent {

    private final Screen screen;
    private String count = "";
    private boolean selected;
    private boolean hover;

    public NavItem(Screen screen, Runnable onClick) {
        this.screen = screen;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setAlignmentX(LEFT_ALIGNMENT);
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });
    }

    public Screen getScreen() {
        return screen;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    /** Text shown on the right, e.g. the number of due cards; empty hides it. */
    public void setCount(String count) {
        this.count = count == null ? "" : count;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 30);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 30);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        int w = getWidth(), h = getHeight();
        if (selected || hover) {
            g2.setColor(selected ? Theme.PRESSED : Theme.HOVER);
            g2.fillRoundRect(0, 0, w, h, 8, 8);
        }

        g2.setFont(Theme.sans(selected ? Theme.Weight.MEDIUM : Theme.Weight.REGULAR, Theme.BODY));
        FontMetrics fm = g2.getFontMetrics();
        int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(selected ? Theme.INK : Theme.INK_2);
        g2.drawString(screen.title(), 10, baseline);

        if (!count.isEmpty()) {
            g2.setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.SMALL));
            FontMetrics cm = g2.getFontMetrics();
            g2.setColor(Theme.INK_3);
            g2.drawString(count, w - 10 - cm.stringWidth(count), baseline);
        }
        g2.dispose();
    }
}
