package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;

/**
 * Scaffold every screen shares: a serif title, a one-line subtitle, an optional
 * row of actions on the right, then the body. Keeping this in one class is what
 * makes all screens line up to the same left edge and the same baseline.
 */
public class Page extends JPanel {

    private final JLabel subtitle = new JLabel();
    private final JPanel actions = new JPanel();

    public Page(String title) {
        super(new BorderLayout());
        setBackground(Theme.PAPER);
        setBorder(BorderFactory.createEmptyBorder(Theme.PAGE_PAD_TOP, Theme.PAGE_PAD_X, 0, Theme.PAGE_PAD_X));

        JLabel heading = new JLabel(title);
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

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 8 * Theme.U, 0));
        header.add(titles, BorderLayout.WEST);
        header.add(actions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
    }

    public void setSubtitle(String text) {
        subtitle.setText(text);
    }

    public void addAction(JComponent action) {
        if (actions.getComponentCount() > 0) actions.add(Box.createHorizontalStrut(2 * Theme.U));
        actions.add(action);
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

    public static JLabel label(String text, float size, Theme.Weight weight, java.awt.Color color) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.sans(weight, size));
        l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** A section heading inside a page: medium weight, small, ink. */
    public static JLabel sectionTitle(String text) {
        JLabel l = label(text, Theme.BODY, Theme.Weight.SEMIBOLD, Theme.INK);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 2 * Theme.U, 0));
        return l;
    }
}
