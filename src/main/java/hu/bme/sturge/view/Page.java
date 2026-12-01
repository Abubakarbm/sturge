package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Rectangle;

/**
 * Scaffold every screen shares: a serif title, a one-line subtitle, an optional
 * row of actions on the right, then the body. Keeping this in one class is what
 * makes all screens line up to the same left edge and the same baseline.
 */
public class Page extends JPanel {

    private final JLabel heading = new JLabel();
    private final JLabel subtitle = new JLabel();
    private final JPanel actions = new JPanel();

    public Page(String title) {
        super(new BorderLayout());
        setBackground(Theme.PAPER);
        setBorder(BorderFactory.createEmptyBorder(Theme.PAGE_PAD_TOP, Theme.PAGE_PAD_X, 0, Theme.PAGE_PAD_X));

        heading.setText(title);
        heading.setFont(Theme.serif(Theme.TITLE));
        heading.setForeground(Theme.INK);

        subtitle.setFont(Theme.sans(Theme.BODY));
        subtitle.setForeground(Theme.INK_2);

        JPanel titles = column();
        titles.add(heading);
        titles.add(Box.createVerticalStrut(Theme.U));
        titles.add(subtitle);

        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));

        JPanel header = new JPanel(new BorderLayout(6 * Theme.U, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8 * Theme.U, 0));
        header.add(titles, BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
    }

    public void setTitle(String text) {
        heading.setText(text);
    }

    public void setSubtitle(String text) {
        subtitle.setText(text == null || text.isEmpty() ? " " : text);
    }

    public void addAction(JComponent action) {
        if (actions.getComponentCount() > 0) actions.add(Box.createHorizontalStrut(2 * Theme.U));
        actions.add(action);
    }

    public void clearActions() {
        actions.removeAll();
        actions.revalidate();
        actions.repaint();
    }

    public void setBody(JComponent body) {
        add(body, BorderLayout.CENTER);
    }

    // ------------------------------------------------------- shared helpers

    /** A transparent vertical stack whose children align to the left edge. */
    public static JPanel column() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    public static JLabel label(String text, float size, Theme.Weight weight, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.sans(weight, size));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** A section heading inside a page: semibold, body size, ink. */
    public static JLabel sectionTitle(String text) {
        JLabel l = label(text, Theme.BODY, Theme.Weight.SEMIBOLD, Theme.INK);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 2 * Theme.U, 0));
        return l;
    }

    /**
     * A row of headline numbers, each with a caption underneath, separated by thin rules:
     * "87% recall today | 74% in 7 days | …". Shared by screens that open with key figures.
     */
    public static JComponent stats(String[] values, String[] captions, float valueSize) {
        return stats(values, captions, valueSize, Theme.BODY);
    }

    /** As above, with smaller captions for the denser rows (a card's details, a session summary). */
    public static JComponent stats(String[] values, String[] captions, float valueSize, float captionSize) {
        JPanel row = new JPanel(new GridLayout(1, values.length));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(720, (int) (valueSize * 2.4)));
        for (int i = 0; i < values.length; i++) {
            final boolean first = i == 0;
            JPanel cell = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (!first) {
                        g.setColor(Theme.RULE);
                        g.fillRect(0, 6, 1, getHeight() - 12);
                    }
                }
            };
            cell.setOpaque(false);
            cell.setBorder(BorderFactory.createEmptyBorder(0, first ? 0 : 6 * Theme.U, 0, 0));
            cell.add(label(values[i], valueSize, Theme.Weight.MEDIUM, Theme.INK), BorderLayout.CENTER);
            cell.add(label(captions[i], captionSize, Theme.Weight.REGULAR, Theme.INK_2), BorderLayout.SOUTH);
            row.add(cell);
        }
        return row;
    }

    /** Shortens {@code s} with an ellipsis until it fits in {@code max} pixels. */
    public static String fit(String s, FontMetrics fm, int max) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ");
        if (fm.stringWidth(s) <= max) return s;
        while (s.length() > 1 && fm.stringWidth(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    /**
     * Wraps a column in a borderless scroll pane. The column implements {@link Scrollable}
     * so it always takes the viewport's width: rows stretch to the page edge and only the
     * vertical direction scrolls.
     */
    public static JScrollPane scroll(ScrollColumn column) {
        JScrollPane s = new JScrollPane(column,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(16);
        return s;
    }

    /** A vertical stack that fills the scroll pane's width. */
    public static class ScrollColumn extends JPanel implements Scrollable {
        public ScrollColumn() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(0, 0, 8 * Theme.U, 0));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 32; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
