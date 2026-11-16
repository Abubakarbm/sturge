package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

/**
 * A button painted from scratch, because Metal's buttons carry a gradient and a bevel.
 *
 * <p>{@link Kind#PRIMARY} is filled with ink and used at most once per screen, so the
 * next step is never in doubt. {@link Kind#QUIET} is text with a hover wash, for
 * everything else. {@link Kind#DANGER} is the primary style in rust, used only on the
 * confirm button of a delete, so a destructive click never looks like a routine one.
 */
public class FlatButton extends JButton {

    public enum Kind { PRIMARY, QUIET, DANGER }

    private final Kind kind;

    public FlatButton(String text, Kind kind) {
        super(text);
        this.kind = kind;
        setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.BODY));
        setForeground(kind == Kind.QUIET ? Theme.INK : Theme.PAPER);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + 32, 34);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        int w = getWidth(), h = getHeight();
        boolean down = getModel().isPressed();
        boolean over = getModel().isRollover();

        if (kind == Kind.PRIMARY) {
            Color fill = !isEnabled() ? Theme.INK_3 : down ? Theme.INK_2 : over ? new Color(0x34322E) : Theme.INK;
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, w, h, 8, 8);
        } else if (kind == Kind.DANGER) {
            g2.setColor(down ? Theme.WARN.darker().darker() : over ? Theme.WARN.darker() : Theme.WARN);
            g2.fillRoundRect(0, 0, w, h, 8, 8);
        } else if (over || down) {
            g2.setColor(down ? Theme.PRESSED : Theme.HOVER);
            g2.fillRoundRect(0, 0, w, h, 8, 8);
        }
        if (isFocusOwner()) {
            g2.setColor(Theme.ACCENT);
            g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
        }

        g2.setFont(getFont());
        g2.setColor(isEnabled() ? getForeground() : (kind == Kind.QUIET ? Theme.INK_3 : Theme.PAPER));
        FontMetrics fm = g2.getFontMetrics();
        int tx = (w - fm.stringWidth(getText())) / 2;
        int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), tx, ty);
        g2.dispose();
    }
}
