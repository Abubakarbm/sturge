package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.StudySession;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.ScrollPaneConstants;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The History screen (use case UC9): every finished session in a sortable {@link JTable}.
 *
 * <p>Three Swing ideas meet here:
 * <ul>
 *   <li><b>Model</b>: {@link SessionTableModel} holds the raw values.</li>
 *   <li><b>Renderers</b>: one component draws every cell, "stamped" like the tree's renderer.
 *       {@link TextCell} formats dates, numbers and durations; {@link AccuracyCell} draws a bar.</li>
 *   <li><b>Sorter and filter</b>: a {@link TableRowSorter} sorts on header click and hides rows
 *       that don't match the subject chosen in the combo box. It reorders the <em>view</em>
 *       only; the model's rows never move, so view and model row numbers differ, and
 *       {@code convertRowIndexToModel} translates between them.</li>
 * </ul>
 */
public class HistoryView extends Page {

    private static final String ALL = "All subjects";
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final AppController controller;
    private final SessionTableModel model = new SessionTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<SessionTableModel> sorter = new TableRowSorter<>(model);
    private final JComboBox<String> filter = Fields.comboBox(ALL);
    private final JPanel empty = Page.column();
    private final JScrollPane scroll;
    private boolean updatingFilter;

    public HistoryView(AppController controller) {
        super("History");
        this.controller = controller;

        configureTable();
        scroll = new JScrollPane(table, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.PAPER);

        Fields.Frame filterFrame = Fields.frame(filter);
        filterFrame.setPreferredSize(new Dimension(220, filterFrame.getPreferredSize().height));
        filterFrame.setMaximumSize(filterFrame.getPreferredSize());
        filter.addActionListener(e -> {
            if (!updatingFilter) applyFilter();
        });
        addAction(filterFrame);

        empty.add(Box.createVerticalStrut(2 * Theme.U));
        empty.add(Page.label("No sessions yet.", 15f, Theme.Weight.MEDIUM, Theme.INK));
        empty.add(Box.createVerticalStrut(2 * Theme.U));
        empty.add(Page.label("Finish a review and it appears here, with its accuracy and time.",
                Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2));

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(0, 0, 6 * Theme.U, 0));
        body.add(scroll, BorderLayout.CENTER);
        body.add(empty, BorderLayout.NORTH);
        setBody(body);
    }

    private void configureTable() {
        table.setRowSorter(sorter);
        sorter.setSortKeys(List.of(new javax.swing.RowSorter.SortKey(SessionTableModel.DATE, SortOrder.DESCENDING)));

        table.setRowHeight(44);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.RULE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setBackground(Theme.PAPER);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(Theme.ACCENT_SOFT);
        table.setSelectionForeground(Theme.INK);
        table.setFocusable(false);

        // Renderers are chosen by the column's class (from getColumnClass), so one line per type.
        TextCell text = new TextCell();
        table.setDefaultRenderer(LocalDateTime.class, text);
        table.setDefaultRenderer(String.class, text);
        table.setDefaultRenderer(Integer.class, text);
        table.setDefaultRenderer(Duration.class, text);
        table.setDefaultRenderer(Double.class, new AccuracyCell());

        JTableHeader header = table.getTableHeader();
        header.setDefaultRenderer(new HeaderCell());
        header.setReorderingAllowed(false);
        header.setBackground(Theme.PAPER);
        header.setPreferredSize(new Dimension(0, 36));

        TableColumnModel cols = table.getColumnModel();
        int[] widths = {190, 220, 80, 90, 170, 90};
        for (int i = 0; i < widths.length; i++) cols.getColumn(i).setPreferredWidth(widths[i]);
    }

    // ---------------------------------------------------------------- data

    public void refresh() {
        List<StudySession> sessions = controller.getLibrary().getSessions();
        model.setSessions(sessions);

        // Rebuild the filter's choices from the subjects that appear in the history.
        // updatingFilter stops the combo's own change events from re-filtering midway.
        Object chosen = filter.getSelectedItem();
        Set<String> names = new LinkedHashSet<>();
        names.add(ALL);
        sessions.forEach(s -> names.add(s.getSubjectName()));
        updatingFilter = true;
        filter.removeAllItems();
        names.forEach(filter::addItem);
        filter.setSelectedItem(names.contains(chosen) ? chosen : ALL);
        updatingFilter = false;
        applyFilter();

        boolean none = sessions.isEmpty();
        empty.setVisible(none);
        scroll.setVisible(!none);
        filter.getParent().setVisible(!none);
    }

    private void applyFilter() {
        Object chosen = filter.getSelectedItem();
        if (chosen == null || ALL.equals(chosen)) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter(
                    "^" + java.util.regex.Pattern.quote(chosen.toString()) + "$", SessionTableModel.SUBJECT));
        }
        updateSummary();
    }

    /** "12 sessions · 340 answers · 87% not Again", over the rows currently visible. */
    private void updateSummary() {
        List<StudySession> shown = new ArrayList<>();
        for (int i = 0; i < table.getRowCount(); i++) {
            shown.add(model.sessionAt(table.convertRowIndexToModel(i)));
        }
        if (shown.isEmpty()) {
            setSubtitle("Every finished study session.");
            return;
        }
        int answers = shown.stream().mapToInt(StudySession::getReviews).sum();
        int again = shown.stream().mapToInt(s -> s.count(hu.bme.sturge.model.Rating.AGAIN)).sum();
        long pct = answers == 0 ? 0 : Math.round(100.0 * (answers - again) / answers);
        setSubtitle(shown.size() + (shown.size() == 1 ? " session" : " sessions") + "  ·  "
                + answers + " answers  ·  " + pct + "% not Again");
    }

    // ----------------------------------------------------------- renderers

    /** Header cells: small, medium weight, secondary ink, one hairline underneath. */
    private static final class HeaderCell extends JLabel implements TableCellRenderer {
        HeaderCell() {
            setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.SMALL));
            setForeground(Theme.INK_2);
            setOpaque(true);
            setBackground(Theme.PAPER);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.RULE),
                    BorderFactory.createEmptyBorder(0, 0, 0, 12)));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            // Show which column is sorted, and which way, with a small arrow after its name.
            String arrow = "";
            var keys = table.getRowSorter().getSortKeys();
            if (!keys.isEmpty() && keys.get(0).getColumn() == table.convertColumnIndexToModel(column)) {
                arrow = keys.get(0).getSortOrder() == SortOrder.ASCENDING ? "  ↑" : "  ↓";
            }
            setText(value + arrow);
            setHorizontalAlignment(isNumeric(table, column) ? SwingConstants.RIGHT : SwingConstants.LEFT);
            return this;
        }
    }

    /** Dates, names, counts and durations, each formatted for reading. */
    private static final class TextCell extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            int modelColumn = table.convertColumnIndexToModel(column);
            setText(switch (modelColumn) {
                case SessionTableModel.DATE -> DATE.format((LocalDateTime) value);
                case SessionTableModel.TIME -> StudyView.duration((Duration) value);
                default -> String.valueOf(value);
            });
            setFont(Theme.sans(modelColumn == SessionTableModel.SUBJECT ? Theme.Weight.MEDIUM : Theme.Weight.REGULAR,
                    Theme.BODY));
            setForeground(modelColumn == SessionTableModel.DATE ? Theme.INK_2 : Theme.INK);
            setBackground(selected ? Theme.ACCENT_SOFT : Theme.PAPER);
            setHorizontalAlignment(isNumeric(table, column) ? SwingConstants.RIGHT : SwingConstants.LEFT);
            setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
            return this;
        }
    }

    /** Accuracy as a short bar plus a percentage, drawn with Graphics2D. */
    private static final class AccuracyCell extends JComponent implements TableCellRenderer {
        private double value;
        private boolean selected;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            this.value = value instanceof Double d ? d : 0;
            this.selected = selected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(selected ? Theme.ACCENT_SOFT : Theme.PAPER);
            g2.fillRect(0, 0, w, h);

            String pct = Math.round(value * 100) + "%";
            g2.setFont(Theme.sans(Theme.BODY));
            FontMetrics fm = g2.getFontMetrics();
            int textW = fm.stringWidth("100%");
            int barX = 0, barW = Math.max(20, w - textW - 28), y = h / 2 - 2;
            g2.setColor(Theme.RULE);
            g2.fillRoundRect(barX, y, barW, 4, 4, 4);
            g2.setColor(value < 0.7 ? Theme.WARN : Theme.ACCENT); // below 70 % is worth noticing
            g2.fillRoundRect(barX, y, (int) Math.max(4, barW * value), 4, 4, 4);
            g2.setColor(Theme.INK);
            g2.drawString(pct, w - 12 - fm.stringWidth(pct), (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private static boolean isNumeric(JTable table, int column) {
        int c = table.convertColumnIndexToModel(column);
        return c == SessionTableModel.CARDS || c == SessionTableModel.ANSWERS || c == SessionTableModel.TIME;
    }
}
