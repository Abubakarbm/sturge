package hu.bme.sturge.view;

import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import javax.swing.BorderFactory;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A list of every topic with a checkbox, for choosing which topics a deadline covers.
 *
 * <p>A plain {@code JList} needs Ctrl+click to select several rows, which few people know.
 * Here a plain click <em>toggles</em> a row. The trick is a custom selection model:
 * {@code JList} calls {@code setSelectionInterval} on every click, and this model turns
 * that call into "flip the clicked row" instead of "select only this row".
 */
public class TopicPicker extends JList<TopicPicker.Item> {

    /** One row: the topic plus its subject's name, shown as "Analysis 2 · Power series". */
    public record Item(Subject subject, Topic topic) {
        @Override
        public String toString() {
            return subject.getName() + "  ·  " + topic.getName();
        }
    }

    public TopicPicker(StudyLibrary library, Set<java.util.UUID> preselected) {
        List<Item> items = new ArrayList<>();
        for (Subject s : library.getSubjects()) {
            for (Topic t : library.getTopics(s)) items.add(new Item(s, t));
        }
        setListData(items.toArray(Item[]::new));
        setSelectionModel(new ToggleSelection());
        for (int i = 0; i < items.size(); i++) {
            if (preselected.contains(items.get(i).topic().getId())) addSelectionInterval(i, i);
        }
        setCellRenderer(new CheckRow());
        setOpaque(false);
        setFixedCellHeight(30);
        setVisibleRowCount(6);
        setBorder(BorderFactory.createEmptyBorder());
    }

    public List<Topic> chosenTopics() {
        return getSelectedValuesList().stream().map(Item::topic).toList();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(360, getFixedCellHeight() * getVisibleRowCount());
    }

    /** Turns every "select this row" into "toggle this row". */
    private static final class ToggleSelection extends DefaultListSelectionModel {
        private boolean dragging;

        ToggleSelection() {
            setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        }

        @Override
        public void setSelectionInterval(int from, int to) {
            // A mouse drag repeats this call for the same row; toggle only on the first one.
            if (getValueIsAdjusting() && dragging) return;
            dragging = getValueIsAdjusting();
            if (isSelectedIndex(from)) removeSelectionInterval(from, to);
            else addSelectionInterval(from, to);
        }

        @Override
        public void setValueIsAdjusting(boolean adjusting) {
            if (!adjusting) dragging = false;
            super.setValueIsAdjusting(adjusting);
        }
    }

    /** A drawn checkbox and the row's text; the accent fills checked boxes. */
    private static final class CheckRow extends JComponent implements ListCellRenderer<Item> {
        private String text = "";
        private boolean checked;

        @Override
        public Component getListCellRendererComponent(JList<? extends Item> list, Item value, int index,
                                                      boolean selected, boolean focused) {
            text = value == null ? "" : value.toString();
            checked = selected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            int h = getHeight(), box = 14, y = (h - box) / 2;
            if (checked) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(2, y, box, box, 4, 4);
                g2.setColor(Theme.PAPER);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawPolyline(new int[]{5, 8, 13}, new int[]{y + 7, y + 10, y + 4}, 3);
            } else {
                g2.setColor(Theme.FIELD_EDGE);
                g2.drawRoundRect(2, y, box, box, 4, 4);
            }
            g2.setFont(Theme.sans(Theme.BODY));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(Theme.INK);
            g2.drawString(Page.fit(text, fm, getWidth() - 30), 26, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}
