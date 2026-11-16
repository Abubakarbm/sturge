package hu.bme.sturge.view;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** A thin scroll bar: no arrow buttons, no track, a rounded thumb that darkens on hover. */
public class MinimalScrollBarUI extends BasicScrollBarUI {

    private static final int WIDTH = 10;

    /** Swing creates UI delegates through this static factory (see Theme: "ScrollBarUI"). */
    public static ComponentUI createUI(JComponent c) {
        return new MinimalScrollBarUI();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    private static JButton zeroButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return scrollbar.getOrientation() == VERTICAL
                ? new Dimension(WIDTH, 48) : new Dimension(48, WIDTH);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        g.setColor(c.getParent() != null ? c.getParent().getBackground() : Theme.PAPER);
        g.fillRect(r.x, r.y, r.width, r.height);
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
        if (r.isEmpty() || !scrollbar.isEnabled()) return;
        Graphics2D g2 = Theme.smooth(g);
        Color thumb = isThumbRollover() || isDragging ? Theme.INK_3 : Theme.RULE.darker();
        g2.setColor(thumb);
        int pad = 3;
        boolean vertical = scrollbar.getOrientation() == VERTICAL;
        int x = r.x + (vertical ? pad : 0);
        int y = r.y + (vertical ? 0 : pad);
        int w = vertical ? r.width - 2 * pad : r.width;
        int h = vertical ? r.height : r.height - 2 * pad;
        int arc = vertical ? w : h;
        g2.fillRoundRect(x, y, w, h, arc, arc);
        g2.dispose();
    }
}
