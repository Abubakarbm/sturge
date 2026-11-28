package hu.bme.sturge.view;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;

import javax.swing.table.AbstractTableModel;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Feeds the Deadlines table: one row per deadline, raw values per cell (as in
 * {@link SessionTableModel}), so sorting the Due or Effort column sorts by value.
 *
 * <p>Two things it needs from outside, passed in rather than looked up, so the model
 * stays a plain, testable class:
 * <ul>
 *   <li>how to describe a deadline's topics ({@code topicLabel}), since topic names live
 *       in the library, not in the deadline;</li>
 *   <li>which deadlines are part of a workload warning ({@link #setFlagged}).</li>
 * </ul>
 */
public class DeadlineTableModel extends AbstractTableModel {

    public static final int DONE = 0, DUE = 1, TITLE = 2, TYPE = 3, TOPICS = 4, EFFORT = 5, LEFT = 6;

    private static final String[] NAMES = {"", "Due", "Title", "Type", "Topics", "Effort", "Left"};
    private static final Class<?>[] TYPES = {
            Boolean.class, LocalDate.class, String.class, DeadlineType.class, String.class, Double.class, Long.class};

    private final Function<Deadline, String> topicLabel;
    private List<Deadline> deadlines = List.of();
    private Set<Deadline> flagged = Set.of();
    private LocalDate today = LocalDate.now();

    public DeadlineTableModel(Function<Deadline, String> topicLabel) {
        this.topicLabel = topicLabel;
    }

    public void setDeadlines(List<Deadline> deadlines, LocalDate today) {
        this.deadlines = List.copyOf(deadlines);
        this.today = today;
        fireTableDataChanged();
    }

    public void setFlagged(Set<Deadline> flagged) {
        this.flagged = Set.copyOf(flagged);
        fireTableDataChanged();
    }

    public Deadline deadlineAt(int row) {
        return deadlines.get(row);
    }

    /** True if the deadline in {@code row} is part of a workload warning. */
    public boolean isFlagged(int row) {
        return flagged.contains(deadlines.get(row));
    }

    public LocalDate getToday() {
        return today;
    }

    @Override
    public int getRowCount() {
        return deadlines.size();
    }

    @Override
    public int getColumnCount() {
        return NAMES.length;
    }

    @Override
    public String getColumnName(int column) {
        return NAMES[column];
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return TYPES[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        Deadline d = deadlines.get(row);
        return switch (column) {
            case DONE -> d.isCompleted();
            case DUE -> d.getDueDate();
            case TITLE -> d.getName();
            case TYPE -> d.getType();
            case TOPICS -> topicLabel.apply(d);
            case EFFORT -> d.getEffortHours();
            case LEFT -> d.daysUntilDue(today);
            default -> throw new IndexOutOfBoundsException("No column " + column);
        };
    }

    /**
     * Read only. The Done box is toggled by a click that goes to the controller
     * (see {@code DeadlinesView}), not by an in-table editor, so the view never changes
     * the model on its own.
     */
    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
