package hu.bme.sturge.view;

import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A TableModel is plain logic too: no window is needed to check what the table will show. */
class SessionTableModelTest {

    private final LocalDateTime start = LocalDateTime.of(2026, 11, 24, 18, 0);

    private StudySession session(Subject subject, int again, int good) {
        return new StudySession(start, Duration.ofMinutes(12), subject, good,
                Map.of(Rating.AGAIN, again, Rating.GOOD, good));
    }

    @Test
    void oneRowPerSessionAndSixColumns() {
        SessionTableModel m = new SessionTableModel();
        m.setSessions(List.of(session(null, 1, 9), session(new Subject("Analysis 2"), 0, 5)));
        assertEquals(2, m.getRowCount());
        assertEquals(6, m.getColumnCount());
        assertEquals("Accuracy", m.getColumnName(SessionTableModel.ACCURACY));
    }

    @Test
    void cellsHoldRawValuesSoSortingIsByValue() {
        SessionTableModel m = new SessionTableModel();
        m.setSessions(List.of(session(new Subject("Analysis 2"), 1, 9)));
        assertEquals(start, m.getValueAt(0, SessionTableModel.DATE));
        assertEquals("Analysis 2", m.getValueAt(0, SessionTableModel.SUBJECT));
        assertEquals(9, m.getValueAt(0, SessionTableModel.CARDS));
        assertEquals(10, m.getValueAt(0, SessionTableModel.ANSWERS));
        assertEquals(0.9, (Double) m.getValueAt(0, SessionTableModel.ACCURACY), 1e-9);
        assertEquals(Duration.ofMinutes(12), m.getValueAt(0, SessionTableModel.TIME));
    }

    @Test
    void columnClassesMatchTheValues() {
        SessionTableModel m = new SessionTableModel();
        assertEquals(LocalDateTime.class, m.getColumnClass(SessionTableModel.DATE));
        assertEquals(Integer.class, m.getColumnClass(SessionTableModel.CARDS));
        assertEquals(Double.class, m.getColumnClass(SessionTableModel.ACCURACY));
        assertEquals(Duration.class, m.getColumnClass(SessionTableModel.TIME));
    }

    @Test
    void historyIsReadOnly() {
        SessionTableModel m = new SessionTableModel();
        m.setSessions(List.of(session(null, 0, 3)));
        assertFalse(m.isCellEditable(0, SessionTableModel.SUBJECT));
    }
}
