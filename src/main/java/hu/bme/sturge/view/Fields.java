package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/**
 * Factory for text inputs that match the theme.
 *
 * <p>Metal draws a square, bevelled border around every input. Changing that per field
 * is not enough, because a rounded border still leaves the component's square
 * background showing at the corners. The fix used here is composition: the input itself
 * paints nothing (no border, not opaque), and it sits inside a {@link Frame} panel that
 * paints a rounded background and a 1-pixel outline, which turns to the accent colour
 * while the input has keyboard focus.
 */
public final class Fields {

    private Fields() {
    }

    public static JTextField textField(String value) {
        JTextField f = new JTextField(value == null ? "" : value);
        f.setFont(Theme.sans(Theme.BODY));
        f.setOpaque(false);
        f.setBorder(BorderFactory.createEmptyBorder());
        return f;
    }

    public static JTextArea textArea(String value, int rows) {
        JTextArea a = new JTextArea(value == null ? "" : value, rows, 30);
        a.setFont(Theme.sans(Theme.BODY));
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setBorder(BorderFactory.createEmptyBorder());
        // A text area normally inserts a tab character on Tab. In a form, Tab should move
        // to the next field, so the area inherits the window's normal traversal keys.
        a.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        a.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        return a;
    }

    /** Wraps a single-line field in its frame. */
    public static Frame frame(JTextField field) {
        return new Frame(field, field, false);
    }

    /** Wraps a text area (in a borderless scroll pane) in its frame. */
    public static Frame frame(JTextArea area) {
        JScrollPane scroll = new JScrollPane(area,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        return new Frame(scroll, area, true);
    }

    /**
     * A combo box in the same style as the text fields. Its look comes from
     * {@link FlatComboBoxUI}; its border is the shared {@link Frame}.
     */
    @SafeVarargs
    public static <T> JComboBox<T> comboBox(T... items) {
        JComboBox<T> c = new JComboBox<>(items);
        c.setUI(new FlatComboBoxUI());
        c.setRenderer(FlatComboBoxUI.rowRenderer());
        c.setFont(Theme.sans(Theme.BODY));
        c.setOpaque(false);
        c.setBorder(BorderFactory.createEmptyBorder());
        c.setMaximumRowCount(12);
        return c;
    }

    /** Wraps a combo box in its frame. Less right padding: the chevron needs the room. */
    public static Frame frame(JComboBox<?> combo) {
        Frame f = new Frame(combo, combo, false);
        f.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 4));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, f.getPreferredSize().height));
        return f;
    }

    /** Wraps a list (such as a {@link TopicPicker}) in a borderless scroll pane and a frame. */
    public static Frame frame(JList<?> list) {
        JScrollPane scroll = new JScrollPane(list,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        Frame f = new Frame(scroll, list, true);
        f.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
        return f;
    }

    /** The rounded box around an input. */
    public static final class Frame extends JPanel {
        private boolean focused;

        Frame(JComponent content, JComponent focusSource, boolean multiline) {
            super(new BorderLayout());
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setBorder(BorderFactory.createEmptyBorder(multiline ? 8 : 7, 10, multiline ? 8 : 7, 6));
            add(content, BorderLayout.CENTER);
            if (!multiline) {
                setMaximumSize(new Dimension(Integer.MAX_VALUE, getPreferredSize().height));
            }
            focusSource.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { focused = true; repaint(); }
                @Override public void focusLost(FocusEvent e) { focused = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(Theme.FIELD);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 8, 8);
            g2.setColor(focused ? Theme.ACCENT : Theme.FIELD_EDGE);
            g2.setStroke(new BasicStroke(focused ? 1.5f : 1f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
            g2.dispose();
        }
    }
}
