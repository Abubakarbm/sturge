package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/** Left column: wordmark, the five screens, then the subject tree. */
public class Sidebar extends JPanel {

    public static final int WIDTH = 248;

    private final Map<Screen, NavItem> items = new EnumMap<>(Screen.class);
    private final SubjectTree tree = new SubjectTree();
    private final AppController controller;

    public Sidebar(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        setBackground(Theme.SIDEBAR);
        setPreferredSize(new Dimension(WIDTH, 0));
        setBorder(BorderFactory.createEmptyBorder(6 * Theme.U, 3 * Theme.U, 4 * Theme.U, 3 * Theme.U));

        JPanel top = Page.column();

        JLabel mark = new JLabel("Sturge");
        mark.setFont(Theme.serif(21f));
        mark.setForeground(Theme.INK);
        mark.setBorder(BorderFactory.createEmptyBorder(0, 10, 6 * Theme.U, 0));
        mark.setAlignmentX(LEFT_ALIGNMENT);
        top.add(mark);

        for (Screen s : Screen.values()) {
            NavItem item = new NavItem(s, () -> controller.navigate(s));
            items.put(s, item);
            top.add(item);
            top.add(Box.createVerticalStrut(2));
        }
        top.add(Box.createVerticalStrut(7 * Theme.U));
        top.add(subjectsHeader());
        top.add(Box.createVerticalStrut(Theme.U));

        JScrollPane scroll = new JScrollPane(tree,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);

        tree.addTreeSelectionListener(e -> {
            if (tree.getSelectionPath() != null) controller.navigate(Screen.LIBRARY);
        });
    }

    /** "Subjects" with a small add affordance on the right. */
    private JPanel subjectsHeader() {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        row.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4));

        JLabel label = Page.label("Subjects", Theme.SMALL, Theme.Weight.MEDIUM, Theme.INK_2);
        row.add(label, BorderLayout.WEST);

        JLabel add = new JLabel("+") {
            private boolean hover;
            {
                setFont(Theme.sans(16f));
                setForeground(Theme.INK_3);
                setHorizontalAlignment(CENTER);
                setPreferredSize(new Dimension(24, 24));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setToolTipText("New subject");
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; setForeground(Theme.INK); repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; setForeground(Theme.INK_3); repaint(); }
                    @Override public void mouseClicked(MouseEvent e) { controller.newSubject(); }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (hover) {
                    var g2 = Theme.smooth(g);
                    g2.setColor(Theme.HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        row.add(add, BorderLayout.EAST);
        return row;
    }

    public void select(Screen screen) {
        items.forEach((s, item) -> item.setSelected(s == screen));
        if (screen != Screen.LIBRARY) tree.clearSelection();
    }

    public void refresh(LocalDate today) {
        tree.reload(controller.getLibrary(), today);
        int due = controller.getLibrary().getDueCards(today).size();
        items.get(Screen.TODAY).setCount(due > 0 ? String.valueOf(due) : "");
        int deadlines = controller.getLibrary().getUpcomingDeadlines(today, Integer.MAX_VALUE).size();
        items.get(Screen.DEADLINES).setCount(deadlines > 0 ? String.valueOf(deadlines) : "");
    }

    /** A single hairline on the right edge separates the sidebar from the page. */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(Theme.RULE);
        g.fillRect(getWidth() - 1, 0, 1, getHeight());
    }
}
