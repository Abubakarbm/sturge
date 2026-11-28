package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.scheduler.Conflict;
import hu.bme.sturge.scheduler.DeadlineAnalyzer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.ScrollPaneConstants;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The Deadlines screen (use cases UC6 and UC7): workload warnings on top, then every
 * deadline in a sortable {@link JTable}.
 *
 * <p>Interaction, all routed through the controller:
 * <ul>
 *   <li>click the box in the first column: mark done / not done;</li>
 *   <li>double-click a row: edit it;</li>
 *   <li>select a row: Edit and Delete apply to it (also F2 and Delete from the menu).</li>
 * </ul>
 */
public class DeadlinesView extends Page {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final String OPEN = "Open", ALL = "All", DONE = "Completed";

    private final AppController controller;
    private final DeadlineTableModel model;
    private final JTable table;
    private final TableRowSorter<DeadlineTableModel> sorter;
    private final JComboBox<String> filter = Fields.comboBox(OPEN, ALL, DONE);
    private final JPanel warnings = Page.column();
    private final JPanel empty = Page.column();
    private final JScrollPane scroll;
    private final FlatButton edit = new FlatButton("Edit", FlatButton.Kind.QUIET);
    private final FlatButton delete = new FlatButton("Delete", FlatButton.Kind.QUIET);

    public DeadlinesView(AppController controller) {
        super("Deadlines");
        this.controller = controller;
        this.model = new DeadlineTableModel(controller::topicLabel);
        this.table = new JTable(model);
        this.sorter = new TableRowSorter<>(model);

        configureTable();
        scroll = new JScrollPane(table, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.PAPER);

        Fields.Frame filterFrame = Fields.frame(filter);
        filterFrame.setPreferredSize(new Dimension(140, filterFrame.getPreferredSize().height));
        filterFrame.setMaximumSize(filterFrame.getPreferredSize());
        filter.addActionListener(e -> applyFilter());
        addAction(filterFrame);

        edit.addActionListener(e -> selected().ifPresent(controller::editDeadline));
        delete.addActionListener(e -> selected().ifPresent(controller::delete));
        addAction(edit);
        addAction(delete);
        FlatButton add = new FlatButton("New deadline", FlatButton.Kind.PRIMARY);
        add.addActionListener(e -> controller.newDeadline());
        addAction(add);

        empty.add(Box.createVerticalStrut(2 * Theme.U));
        empty.add(Page.label("No deadlines yet.", 15f, Theme.Weight.MEDIUM, Theme.INK));
        empty.add(Box.createVerticalStrut(2 * Theme.U));
        empty.add(Page.label("Add homework, midterms and exams. Their topics are studied first as they get close.",
                Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2));

        JPanel top = Page.column();
        top.add(warnings);
        top.add(empty);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(0, 0, 6 * Theme.U, 0));
        body.add(top, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);
        setBody(body);
    }

    private void configureTable() {
        table.setRowSorter(sorter);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(DeadlineTableModel.DUE, SortOrder.ASCENDING)));
        sorter.setSortable(DeadlineTableModel.DONE, false);
        TableStyle.apply(table, c -> c == DeadlineTableModel.EFFORT || c == DeadlineTableModel.LEFT);

        TextCell text = new TextCell();
        for (Class<?> c : new Class<?>[]{LocalDate.class, String.class, DeadlineType.class, Double.class, Long.class}) {
            table.setDefaultRenderer(c, text);
        }
        table.setDefaultRenderer(Boolean.class, new DoneCell());

        TableColumnModel cols = table.getColumnModel();
        int[] widths = {44, 110, 230, 90, 270, 70, 100};
        for (int i = 0; i < widths.length; i++) cols.getColumn(i).setPreferredWidth(widths[i]);
        cols.getColumn(DeadlineTableModel.DONE).setMaxWidth(44);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            selected().ifPresent(controller::selectDeadline);
            updateButtons();
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewRow = table.rowAtPoint(e.getPoint());
                if (viewRow < 0) return;
                Deadline d = model.deadlineAt(table.convertRowIndexToModel(viewRow));
                int column = table.convertColumnIndexToModel(table.columnAtPoint(e.getPoint()));
                if (column == DeadlineTableModel.DONE) controller.toggleCompleted(d);
                else if (e.getClickCount() == 2) controller.editDeadline(d);
            }
        });
    }

    // -------------------------------------------------------------- data

    public void refresh() {
        LocalDate today = controller.today();
        List<Deadline> all = controller.getLibrary().getAllDeadlines();
        List<Conflict> conflicts = controller.conflicts();

        Set<Deadline> flagged = new HashSet<>();
        conflicts.forEach(c -> flagged.addAll(c.deadlines()));
        Deadline keep = selected().orElse(null);
        model.setDeadlines(all, today);
        model.setFlagged(flagged);
        applyFilter();
        reselect(keep);

        long open = all.stream().filter(d -> !d.isCompleted()).count();
        long week = all.stream().filter(d -> !d.isCompleted())
                .filter(d -> d.daysUntilDue(today) >= 0 && d.daysUntilDue(today) <= 7).count();
        setSubtitle(all.isEmpty() ? "Homework, midterms and exams." : open + " open  ·  " + week + " due this week");

        showWarnings(conflicts);
        empty.setVisible(all.isEmpty());
        scroll.setVisible(!all.isEmpty());
        filter.getParent().setVisible(!all.isEmpty());
        updateButtons();
    }

    /** One line per warning, or a single quiet line saying there are none. */
    private void showWarnings(List<Conflict> conflicts) {
        warnings.removeAll();
        if (controller.getLibrary().getAllDeadlines().isEmpty()) {
            warnings.revalidate();
            return;
        }
        if (conflicts.isEmpty()) {
            warnings.add(Page.label("No workload conflicts in the next " + DeadlineAnalyzer.HORIZON_DAYS + " days.",
                    Theme.BODY, Theme.Weight.REGULAR, Theme.INK_3));
        } else {
            warnings.add(Page.sectionTitle(conflicts.size() == 1 ? "1 workload warning" : conflicts.size() + " workload warnings"));
            double limit = controller.getLibrary().getDailyLimitHours();
            for (Conflict c : conflicts) warnings.add(new WarningLine(c.describe(limit)));
        }
        warnings.add(Box.createVerticalStrut(6 * Theme.U));
        warnings.revalidate();
        warnings.repaint();
    }

    private void applyFilter() {
        Object f = filter.getSelectedItem();
        if (OPEN.equals(f)) {
            sorter.setRowFilter(RowFilter.regexFilter("false", DeadlineTableModel.DONE));
        } else if (DONE.equals(f)) {
            sorter.setRowFilter(RowFilter.regexFilter("true", DeadlineTableModel.DONE));
        } else {
            sorter.setRowFilter(null);
        }
    }

    private Optional<Deadline> selected() {
        int row = table.getSelectedRow();
        return row < 0 ? Optional.empty()
                : Optional.of(model.deadlineAt(table.convertRowIndexToModel(row)));
    }

    /** After a refresh the model is new, so the previous selection is found again by identity. */
    private void reselect(Deadline d) {
        if (d == null) return;
        for (int i = 0; i < table.getRowCount(); i++) {
            if (model.deadlineAt(table.convertRowIndexToModel(i)) == d) {
                table.setRowSelectionInterval(i, i);
                return;
            }
        }
    }

    private void updateButtons() {
        boolean any = table.getSelectedRow() >= 0;
        edit.setEnabled(any);
        delete.setEnabled(any);
    }

    // ----------------------------------------------------------- renderers

    /**
     * A rust dot and one sentence that wraps onto more lines when it is long. A warning
     * must never be cut off with "…": the name it would hide is the one the student needs.
     */
    private static final class WarningLine extends JPanel {
        WarningLine(String text) {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
            setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));

            JComponent dot = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = Theme.smooth(g);
                    g2.setColor(Theme.WARN);
                    g2.fillOval(1, 6, 7, 7);
                    g2.dispose();
                }
            };
            dot.setPreferredSize(new Dimension(8, 18));

            JTextArea words = new JTextArea(text);
            words.setFont(Theme.sans(Theme.BODY));
            words.setForeground(Theme.INK);
            words.setLineWrap(true);
            words.setWrapStyleWord(true);
            words.setEditable(false);
            words.setFocusable(false);
            words.setOpaque(false);
            words.setBorder(BorderFactory.createEmptyBorder());

            JPanel dotColumn = new JPanel(new BorderLayout());
            dotColumn.setOpaque(false);
            dotColumn.add(dot, BorderLayout.NORTH);
            add(dotColumn, BorderLayout.WEST);
            add(words, BorderLayout.CENTER);
        }

        /** As tall as its wrapped text, as wide as the page. */
        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    /** The Done column: a drawn checkbox, filled with the accent when the deadline is done. */
    private static final class DoneCell extends JComponent implements TableCellRenderer {
        private boolean done, selected;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            this.done = Boolean.TRUE.equals(value);
            this.selected = selected;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            g2.setColor(selected ? Theme.ACCENT_SOFT : Theme.PAPER);
            g2.fillRect(0, 0, getWidth(), getHeight());
            int box = 16, x = 6, y = (getHeight() - box) / 2;
            if (done) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(x, y, box, box, 5, 5);
                g2.setColor(Theme.PAPER);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawPolyline(new int[]{x + 4, x + 7, x + 12}, new int[]{y + 8, y + 11, y + 5}, 3);
            } else {
                g2.setColor(Theme.FIELD_EDGE);
                g2.drawRoundRect(x, y, box, box, 5, 5);
            }
            g2.dispose();
        }
    }

    /**
     * Every other cell. Colours carry meaning and nothing else: rust for open deadlines
     * due within a week or already past, grey for completed ones, a rust dot before the
     * title of any deadline that is part of a workload warning.
     */
    private static final class TextCell extends DefaultTableCellRenderer {
        private boolean flagged;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            DeadlineTableModel m = (DeadlineTableModel) table.getModel();
            int modelRow = table.convertRowIndexToModel(row);
            int col = table.convertColumnIndexToModel(column);
            Deadline d = m.deadlineAt(modelRow);
            long left = d.daysUntilDue(m.getToday());
            boolean done = d.isCompleted();
            boolean urgent = !done && left <= 7;

            flagged = col == DeadlineTableModel.TITLE && m.isFlagged(modelRow) && !done;
            setText(switch (col) {
                case DeadlineTableModel.DUE -> DATE.format((LocalDate) value);
                case DeadlineTableModel.EFFORT -> hours((Double) value);
                case DeadlineTableModel.LEFT -> done ? "done" : left(left);
                default -> String.valueOf(value);
            });
            Color ink = done ? Theme.INK_3
                    : col == DeadlineTableModel.LEFT && urgent ? Theme.WARN
                    : col == DeadlineTableModel.TOPICS || col == DeadlineTableModel.DUE ? Theme.INK_2
                    : Theme.INK;
            setForeground(ink);
            setFont(Theme.sans(col == DeadlineTableModel.TITLE || (col == DeadlineTableModel.LEFT && urgent)
                    ? Theme.Weight.MEDIUM : Theme.Weight.REGULAR, Theme.BODY));
            setBackground(selected ? Theme.ACCENT_SOFT : Theme.PAPER);
            boolean right = col == DeadlineTableModel.EFFORT || col == DeadlineTableModel.LEFT;
            setHorizontalAlignment(right ? SwingConstants.RIGHT : SwingConstants.LEFT);
            setBorder(BorderFactory.createEmptyBorder(0, flagged ? 16 : 0, 0, 12));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (flagged) {
                Graphics2D g2 = Theme.smooth(g);
                g2.setColor(Theme.WARN);
                g2.fillOval(2, getHeight() / 2 - 3, 7, 7);
                g2.dispose();
            }
        }

        private static String hours(double h) {
            return (h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h)) + " h";
        }

        private static String left(long days) {
            if (days == 0) return "today";
            if (days == 1) return "tomorrow";
            if (days == -1) return "yesterday";
            return days > 0 ? "in " + days + " days" : -days + " days ago";
        }
    }
}
