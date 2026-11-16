package hu.bme.sturge.view;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.plaf.basic.BasicTreeUI;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;

/**
 * The library hierarchy in the sidebar: Subject → Topic → Flashcard.
 *
 * <p>Its data comes from a {@link LibraryTreeModel}, so it never needs rebuilding:
 * when the controller adds, renames or deletes something, the model fires an event
 * and this tree redraws just that branch.
 *
 * <p>The look: no icons, no connecting lines, a full-width selection band, small drawn
 * chevrons. Subjects are medium ink, topics regular, cards smaller and lighter, so
 * the three levels read apart without any decoration.
 */
public class SubjectTree extends JTree {

    private static final int ROW = 28;
    private static final int INDENT = 20; // left + right child indent, set in updateUI

    public SubjectTree(LibraryTreeModel model) {
        super(model);
        setRootVisible(false);
        setShowsRootHandles(true);
        setRowHeight(ROW);
        setOpaque(false);
        setCellRenderer(new Renderer());
        setBorder(BorderFactory.createEmptyBorder());
        setToggleClickCount(0); // a double-click must not fold a subject while selecting it
        getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        putClientProperty("JTree.lineStyle", "None");
        // JTree binds F2 to "start editing the label in place". This tree is not editable, but
        // the binding still swallows the key, so the menu's F2 (Rename…) would never fire while
        // the tree has focus. Mapping F2 to "none" removes the tree's claim on it.
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "none");
        expandSubjects();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        if (getUI() instanceof BasicTreeUI ui) {
            ui.setExpandedIcon(new Chevron(true));
            ui.setCollapsedIcon(new Chevron(false));
            ui.setLeftChildIndent(8);
            ui.setRightChildIndent(12);
        }
    }

    /** Subjects start open (you see the topics), topics start closed (cards stay out of the way). */
    public void expandSubjects() {
        LibraryTreeModel m = (LibraryTreeModel) getModel();
        for (int i = 0; i < m.getChildCount(m.getRoot()); i++) {
            expandPath(m.pathTo(m.getChild(m.getRoot(), i)));
        }
    }

    /** Selects {@code path}, opening its parents and scrolling it into view. */
    public void reveal(TreePath path) {
        if (path.getParentPath() != null) expandPath(path.getParentPath());
        setSelectionPath(path);
        scrollPathToVisible(path);
    }

    /**
     * JTree implements {@code Scrollable}. Returning true here makes the tree exactly as wide
     * as the sidebar, so it can never scroll sideways when a deep row is revealed; long names
     * are shortened with an ellipsis instead.
     */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    /** The selection band spans the full width, not just the label. */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.smooth(g);
        int[] rows = getSelectionRows();
        if (rows != null) {
            g2.setColor(Theme.PRESSED);
            for (int row : rows) {
                Rectangle r = getRowBounds(row);
                if (r != null) g2.fillRoundRect(0, r.y + 1, getWidth(), r.height - 2, 8, 8);
            }
        }
        g2.dispose();
        super.paintComponent(g);
    }

    // ---------------------------------------------------------------- renderer

    /**
     * A JTree does not create one component per node. It asks a single renderer to
     * "become" each node in turn (getTreeCellRendererComponent), then paints it like a
     * rubber stamp. So this class just stores what to draw and paints it.
     */
    private static final class Renderer extends JComponent implements TreeCellRenderer {
        private String name = "";
        private String count = "";
        private int level; // 0 subject, 1 topic, 2 card

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected,
                                                      boolean expanded, boolean leaf, int row, boolean hasFocus) {
            level = value instanceof Subject ? 0 : value instanceof Topic ? 1 : 2;
            name = value instanceof Flashcard c ? c.getName() : String.valueOf(value);
            count = value instanceof Topic t && !t.getCards().isEmpty() ? String.valueOf(t.getCards().size()) : "";
            // The label should reach the tree's right edge, so the topic's card count lines up.
            // Its x position is the indentation for its depth (20 px per level: 8 left + 12 right
            // child indent). Asking the tree for the row's bounds here would recurse forever:
            // the tree is in the middle of computing those bounds by calling this method.
            int x = INDENT * (level + 1);
            int width = tree.getWidth() > 0 ? tree.getWidth() - x : 180;
            setPreferredSize(new Dimension(Math.max(60, width), ROW));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            g2.setFont(switch (level) {
                case 0 -> Theme.sans(Theme.Weight.MEDIUM, Theme.BODY);
                case 1 -> Theme.sans(Theme.BODY);
                default -> Theme.sans(12f);
            });
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();

            int countWidth = 0;
            if (!count.isEmpty()) {
                FontMetrics cm = g2.getFontMetrics(Theme.sans(Theme.SMALL));
                countWidth = cm.stringWidth(count) + 12;
                g2.setFont(cm.getFont());
                g2.setColor(Theme.INK_3);
                g2.drawString(count, getWidth() - 10 - cm.stringWidth(count), baseline);
                g2.setFont(fm.getFont());
            }
            g2.setColor(level == 0 ? Theme.INK : Theme.INK_2);
            g2.drawString(Page.fit(name, fm, getWidth() - 8 - countWidth), 4, baseline);
            g2.dispose();
        }
    }

    // ----------------------------------------------------------------- chevron

    /** A 10-pixel chevron, drawn rather than loaded so it stays sharp at any scale. */
    private static final class Chevron implements Icon {
        private final boolean open;

        Chevron(boolean open) {
            this.open = open;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = Theme.smooth(g);
            g2.setColor(Theme.INK_3);
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            if (open) {
                p.moveTo(x + 2, y + 3.5);
                p.lineTo(x + 5, y + 6.5);
                p.lineTo(x + 8, y + 3.5);
            } else {
                p.moveTo(x + 3.5, y + 2);
                p.lineTo(x + 6.5, y + 5);
                p.lineTo(x + 3.5, y + 8);
            }
            g2.draw(p);
            g2.dispose();
        }

        @Override public int getIconWidth() { return 10; }
        @Override public int getIconHeight() { return 10; }
    }
}
