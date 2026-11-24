package hu.bme.sturge.view;

import hu.bme.sturge.model.StudySession;

import javax.swing.table.AbstractTableModel;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Feeds the History table. Like the tree's model in Phase 2, a {@code TableModel} only
 * answers questions: how many rows, how many columns, what is in cell (row, column).
 * The {@code JTable} asks and draws.
 *
 * <p>Cells return raw values ({@code LocalDateTime}, {@code Integer}, {@code Double},
 * {@code Duration}), never formatted strings. Formatting is the renderers' job, and keeping
 * the raw values means sorting a column sorts by value: 9 before 10, and Monday before Tuesday,
 * instead of in alphabetical order.
 */
public class SessionTableModel extends AbstractTableModel {

    public static final int DATE = 0, SUBJECT = 1, CARDS = 2, ANSWERS = 3, ACCURACY = 4, TIME = 5;

    private static final String[] NAMES = {"Date", "Subject", "Cards", "Answers", "Accuracy", "Time"};
    private static final Class<?>[] TYPES = {
            LocalDateTime.class, String.class, Integer.class, Integer.class, Double.class, Duration.class};

    private List<StudySession> sessions = List.of();

    public void setSessions(List<StudySession> sessions) {
        this.sessions = List.copyOf(sessions);
        fireTableDataChanged(); // the table equivalent of the tree's structure-changed event
    }

    public StudySession sessionAt(int row) {
        return sessions.get(row);
    }

    @Override
    public int getRowCount() {
        return sessions.size();
    }

    @Override
    public int getColumnCount() {
        return NAMES.length;
    }

    @Override
    public String getColumnName(int column) {
        return NAMES[column];
    }

    /** The sorter and the renderers read this to know what kind of value a column holds. */
    @Override
    public Class<?> getColumnClass(int column) {
        return TYPES[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        StudySession s = sessions.get(row);
        return switch (column) {
            case DATE -> s.getStarted();
            case SUBJECT -> s.getSubjectName();
            case CARDS -> s.getCards();
            case ANSWERS -> s.getReviews();
            case ACCURACY -> s.getAccuracy();
            case TIME -> s.getLength();
            default -> throw new IndexOutOfBoundsException("No column " + column);
        };
    }

    /** History is read only. (AbstractTableModel already returns false; stated for clarity.) */
    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
