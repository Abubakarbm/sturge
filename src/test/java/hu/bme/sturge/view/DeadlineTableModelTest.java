package hu.bme.sturge.view;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadlineTableModelTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 24);

    private final Deadline exam = new Deadline("Analysis exam", DeadlineType.EXAM, TODAY.plusDays(10), 12);
    private final Deadline hw = new Deadline("Homework 3", DeadlineType.HOMEWORK, TODAY.plusDays(2), 1.5);

    private DeadlineTableModel model() {
        DeadlineTableModel m = new DeadlineTableModel(d -> d == exam ? "Analysis 2  ·  Series" : "–");
        m.setDeadlines(List.of(exam, hw), TODAY);
        return m;
    }

    @Test
    void cellsHoldRawValues() {
        DeadlineTableModel m = model();
        assertEquals(2, m.getRowCount());
        assertEquals(7, m.getColumnCount());
        assertEquals(false, m.getValueAt(0, DeadlineTableModel.DONE));
        assertEquals(TODAY.plusDays(10), m.getValueAt(0, DeadlineTableModel.DUE));
        assertEquals(DeadlineType.EXAM, m.getValueAt(0, DeadlineTableModel.TYPE));
        assertEquals(12.0, m.getValueAt(0, DeadlineTableModel.EFFORT));
        assertEquals(2L, m.getValueAt(1, DeadlineTableModel.LEFT), "days left is computed from the model's today");
    }

    @Test
    void topicsComeFromTheFunctionPassedIn() {
        assertEquals("Analysis 2  ·  Series", model().getValueAt(0, DeadlineTableModel.TOPICS));
    }

    @Test
    void completingADeadlineShowsInItsRow() {
        DeadlineTableModel m = model();
        hw.setCompleted(true);
        assertEquals(true, m.getValueAt(1, DeadlineTableModel.DONE));
    }

    @Test
    void flaggedRowsAreReported() {
        DeadlineTableModel m = model();
        m.setFlagged(Set.of(hw));
        assertTrue(m.isFlagged(1));
        assertFalse(m.isFlagged(0));
    }

    @Test
    void columnClassesLetTheSorterCompareValues() {
        DeadlineTableModel m = model();
        assertEquals(LocalDate.class, m.getColumnClass(DeadlineTableModel.DUE));
        assertEquals(Double.class, m.getColumnClass(DeadlineTableModel.EFFORT));
        assertEquals(Long.class, m.getColumnClass(DeadlineTableModel.LEFT));
    }

    @Test
    void theTableNeverEditsTheModelItself() {
        DeadlineTableModel m = model();
        for (int c = 0; c < m.getColumnCount(); c++) assertFalse(m.isCellEditable(0, c));
    }
}
