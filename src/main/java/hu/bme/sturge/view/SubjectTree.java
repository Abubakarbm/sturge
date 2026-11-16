package hu.bme.sturge.view;

import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.plaf.basic.BasicTreeUI;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeCellRenderer;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.time.LocalDate;

/**
 * The subject hierarchy in the sidebar.
 *
 * <p>Phase 1 shows Subject → Topic read-only. Phase 2 replaces the default model with
 * a custom {@code TreeModel} over {@link StudyLibrary}, adds flashcards, editing and a
 * context menu. The look is final already: no icons, no connecting lines, a full-width
 * selection band, and small chevrons as the only furniture.
 */
public class SubjectTree extends JTree {

    private static final int ROW = 28;

    public SubjectTree() {
        super(new DefaultTreeModel(new DefaultMutableTreeNode("root")));
        setRootVisible(false);
        setShowsRootHandles(true);
        setRowHeight(ROW);
        setOpaque(false);
        setCellRenderer(new Renderer());
        setBorder(BorderFactory.createEmptyBorder());
        putClientProperty("JTree.lineStyle", "None");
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

    /** Rebuilds the nodes from the library, keeping which subjects were expanded. */
    public void reload(StudyLibrary library, LocalDate today) {
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("root");
        for (Subject s : library.getSubjects()) {
            DefaultMutableTreeNode sn = new DefaultMutableTreeNode(s);
            for (Topic t : library.getTopics(s)) {
                sn.add(new DefaultMutableTreeNode(t, false));
            }
            root.add(sn);
        }
        setModel(new DefaultTreeModel(root));
        for (int i = 0; i < getRowCount(); i++) expandRow(i);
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

    /** Draws a subject in medium ink, a topic in regular secondary ink, and its card count. */
    private static final class Renderer extends JComponent implements TreeCellRenderer {
        private String name = "";
        private String count = "";
        private boolean subject;

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected,
                                                      boolean expanded, boolean leaf, int row, boolean hasFocus) {
            Object o = ((DefaultMutableTreeNode) value).getUserObject();
            subject = o instanceof Subject;
            name = o.toString();
            count = o instanceof Topic t && !t.getCards().isEmpty() ? String.valueOf(t.getCards().size()) : "";
            int width = tree.getWidth() > 0 ? tree.getWidth() - xOffset(tree, row) : 180;
            setPreferredSize(new Dimension(Math.max(60, width), ROW));
            return this;
        }

        private static int xOffset(JTree tree, int row) {
            Rectangle r = tree.getRowBounds(row);
            return r == null ? 0 : r.x;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            g2.setFont(Theme.sans(subject ? Theme.Weight.MEDIUM : Theme.Weight.REGULAR, Theme.BODY));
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
            g2.setColor(subject ? Theme.INK : Theme.INK_2);
            g2.drawString(ellipsize(name, fm, getWidth() - 8 - countWidth), 4, baseline);
            g2.dispose();
        }

        private static String ellipsize(String s, FontMetrics fm, int max) {
            if (fm.stringWidth(s) <= max) return s;
            while (s.length() > 1 && fm.stringWidth(s + "…") > max) s = s.substring(0, s.length() - 1);
            return s + "…";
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
