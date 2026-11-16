package hu.bme.sturge.view;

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
 * One clickable line in a list: a title, an optional grey line under it, and a short
 * value on the right. A hairline above separates it from the previous row.
 *
 * <p>Painted by hand rather than assembled from {@code JLabel}s: a list of 100 cards
 * would otherwise be 300 components, and a hand-painted row can shorten its text with
 * an ellipsis to fit whatever width the window has.
 */
public class ListRow extends JComponent {

    private final String title;
    private final String meta;
    private final String right;
    private final Color rightColor;
    private boolean hover;

    public ListRow(String title, String meta, String right, Color rightColor, Runnable onOpen) {
        this.title = title;
        this.meta = meta == null ? "" : meta;
        this.right = right == null ? "" : right;
        this.rightColor = rightColor == null ? Theme.INK_2 : rightColor;
        setAlignmentX(LEFT_ALIGNMENT);
        if (onOpen != null) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onOpen.run(); }
            });
        }
    }

    private int rowHeight() {
        return meta.isEmpty() ? 44 : 58;
    }

    @Override public Dimension getPreferredSize() { return new Dimension(320, rowHeight()); }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, rowHeight()); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        int w = getWidth(), h = getHeight();
        if (hover) {
            g2.setColor(Theme.HOVER);
            g2.fillRect(0, 1, w, h - 1);
        }
        g2.setColor(Theme.RULE);
        g2.fillRect(0, 0, w, 1);

        int pad = hover ? 8 : 0; // text nudges right on hover: a quiet "this is clickable"
        int baseline = meta.isEmpty() ? 27 : 25;

        g2.setFont(Theme.sans(Theme.BODY));
        FontMetrics rm = g2.getFontMetrics();
        int rightWidth = right.isEmpty() ? 0 : rm.stringWidth(right) + 24;
        g2.setColor(rightColor);
        g2.drawString(right, w - rm.stringWidth(right) - pad, baseline);

        g2.setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.BODY));
        g2.setColor(Theme.INK);
        g2.drawString(Page.fit(title, g2.getFontMetrics(), w - rightWidth - 2 * pad), pad, baseline);

        if (!meta.isEmpty()) {
            g2.setFont(Theme.sans(Theme.SMALL));
            g2.setColor(Theme.INK_2);
            g2.drawString(Page.fit(meta, g2.getFontMetrics(), w - rightWidth - 2 * pad), pad, baseline + 19);
        }
        g2.dispose();
    }
}
