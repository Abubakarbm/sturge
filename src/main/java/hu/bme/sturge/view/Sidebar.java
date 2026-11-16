package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyItem;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/** Left column: wordmark, the five screens, then the subject tree with its context menu. */
public class Sidebar extends JPanel {

    public static final int WIDTH = 248;

    private final Map<Screen, NavItem> items = new EnumMap<>(Screen.class);
    private final SubjectTree tree;
    private final AppController controller;

    /**
     * True while this class changes the tree's selection itself. The tree reports every
     * selection change to its listener, including ones made in code; without this flag
     * "controller selects X → tree selects X → listener tells controller X was selected"
     * would loop.
     */
    private boolean syncing;

    public Sidebar(AppController controller) {
        super(new BorderLayout());
        this.controller = controller;
        this.tree = new SubjectTree(controller.getTreeModel());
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

        // A click in the tree selects that item in the controller.
        tree.addTreeSelectionListener(e -> {
            if (syncing || tree.getSelectionPath() == null) return;
            controller.select((StudyItem) tree.getSelectionPath().getLastPathComponent());
        });
        tree.addMouseListener(new MouseAdapter() {
            // The context-menu gesture is a press on macOS and Linux but a release on
            // Windows, so both are checked.
            @Override public void mousePressed(MouseEvent e) { maybeShowMenu(e); }
            @Override public void mouseReleased(MouseEvent e) { maybeShowMenu(e); }
        });
    }

    // ------------------------------------------------------------ context menu

    private void maybeShowMenu(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path != null) tree.setSelectionPath(path); // right-click also selects
        Object node = path == null ? null : path.getLastPathComponent();
        menuFor(node).show(tree, e.getX(), e.getY());
    }

    /** Builds the menu for whatever was clicked; each entry calls the controller. */
    private JPopupMenu menuFor(Object node) {
        JPopupMenu m = new JPopupMenu();
        if (node instanceof Subject s) {
            m.add(item("New topic", () -> controller.newTopic(s)));
            m.addSeparator();
            m.add(item("Rename…", () -> controller.rename(s)));
            m.add(item("Delete…", () -> controller.delete(s)));
        } else if (node instanceof Topic t) {
            m.add(item("New card", () -> controller.newFlashcard(t)));
            m.addSeparator();
            m.add(item("Rename…", () -> controller.rename(t)));
            JMenu move = new JMenu("Move to");
            Subject current = controller.getLibrary().subjectOf(t).orElse(null);
            for (Subject s : controller.getLibrary().getSubjects()) {
                if (!s.equals(current)) move.add(item(s.getName(), () -> controller.moveTopic(t, s)));
            }
            move.setEnabled(move.getItemCount() > 0);
            m.add(move);
            m.add(item("Delete…", () -> controller.delete(t)));
        } else if (node instanceof Flashcard c) {
            m.add(item("Edit…", () -> controller.rename(c)));
            m.add(item("Delete…", () -> controller.delete(c)));
        } else {
            m.add(item("New subject", controller::newSubject));
        }
        return m;
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem i = new JMenuItem(text);
        i.addActionListener(e -> action.run());
        return i;
    }

    // ------------------------------------------------------------------- header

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

    // ------------------------------------------------------- called by MainFrame

    public void select(Screen screen) {
        items.forEach((s, item) -> item.setSelected(s == screen));
    }

    /** Mirrors the controller's selection in the tree without echoing it back. */
    public void selectInTree(StudyItem item) {
        syncing = true;
        try {
            if (item == null) tree.clearSelection();
            else tree.reveal(controller.getTreeModel().pathTo(item));
        } finally {
            syncing = false;
        }
    }

    public void refresh(LocalDate today) {
        int due = controller.getLibrary().getDueCards(today).size();
        items.get(Screen.TODAY).setCount(due > 0 ? String.valueOf(due) : "");
        int deadlines = controller.getLibrary().getUpcomingDeadlines(today, Integer.MAX_VALUE).size();
        items.get(Screen.DEADLINES).setCount(deadlines > 0 ? String.valueOf(deadlines) : "");
        tree.repaint(); // card counts next to topics
    }

    /** After a large change (a moved topic) the tree is rebuilt; reopen the subjects. */
    public void expandSubjects() {
        tree.expandSubjects();
    }

    /** A single hairline on the right edge separates the sidebar from the page. */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(Theme.RULE);
        g.fillRect(getWidth() - 1, 0, 1, getHeight());
    }
}
