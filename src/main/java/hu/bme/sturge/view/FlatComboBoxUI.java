package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;

/**
 * A combo box without Metal's bevelled grey gradient: the selected value as plain text,
 * a small drawn chevron, and a flat popup list.
 *
 * <p>Swing separates a component (here {@code JComboBox}, which holds the data and the
 * events) from its <em>UI delegate</em>, which only paints and lays it out. Replacing the
 * delegate with {@code setUI(new FlatComboBoxUI())} changes how it looks while every
 * behaviour (keyboard, popup, selection events) stays standard Swing. This is the same
 * mechanism the whole pluggable look-and-feel system is built on.
 */
public class FlatComboBoxUI extends BasicComboBoxUI {

    public static ComponentUI createUI(JComponent c) {
        return new FlatComboBoxUI();
    }

    /** The arrow "button" is just a chevron; the frame around the combo draws the box. */
    @Override
    protected JButton createArrowButton() {
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Theme.smooth(g);
                g2.setColor(Theme.INK_2);
                g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2, cy = getHeight() / 2;
                Path2D p = new Path2D.Float();
                p.moveTo(cx - 4, cy - 2);
                p.lineTo(cx, cy + 2);
                p.lineTo(cx + 4, cy - 2);
                g2.draw(p);
                g2.dispose();
            }
        };
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setContentAreaFilled(false);
        b.setFocusable(false);
        b.setOpaque(false);
        b.setPreferredSize(new Dimension(20, 20));
        return b;
    }

    /** Basic paints a selection-coloured box behind the value when focused; we don't. */
    @Override
    public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
    }

    /** The current value as plain ink text, vertically centred. */
    @Override
    public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
        Object value = comboBox.getSelectedItem();
        if (value == null) return;
        Graphics2D g2 = Theme.smooth(g);
        g2.setFont(comboBox.getFont());
        g2.setColor(comboBox.isEnabled() ? Theme.INK : Theme.INK_3);
        FontMetrics fm = g2.getFontMetrics();
        int y = bounds.y + (bounds.height - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(Page.fit(value.toString(), fm, bounds.width - 4), bounds.x, y);
        g2.dispose();
    }

    /** A flat popup: hairline border, list rows with padding and the accent wash on hover. */
    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup popup = new BasicComboPopup(comboBox) {
            @Override
            protected void configurePopup() {
                super.configurePopup();
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.RULE),
                        BorderFactory.createEmptyBorder(4, 0, 4, 0)));
            }
        };
        popup.getList().setBackground(Theme.PAPER);
        popup.getList().setSelectionBackground(Theme.ACCENT_SOFT);
        popup.getList().setSelectionForeground(Theme.INK);
        return popup;
    }

    /** Renders each row of the popup list with comfortable padding. */
    public static <T> ListCellRenderer<T> rowRenderer() {
        return (JList<? extends T> list, T value, int index, boolean selected, boolean focused) -> {
            javax.swing.JLabel l = new javax.swing.JLabel(value == null ? "" : value.toString());
            l.setFont(Theme.sans(Theme.BODY));
            l.setOpaque(true);
            l.setBackground(selected ? Theme.ACCENT_SOFT : Theme.PAPER);
            l.setForeground(Theme.INK);
            l.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            return (Component) l;
        };
    }
}
