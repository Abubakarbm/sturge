package hu.bme.sturge.view;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Where each date sits in the heatmap, and which shade a day's hours get. */
class CalendarGridTest {

    // 3 December 2026 is a Thursday.
    private static final LocalDate THU = LocalDate.of(2026, 12, 3);

    @Test
    void weeksStartOnMonday() {
        CalendarGrid g = new CalendarGrid(THU, 30);
        assertEquals(3, g.column(THU), "Thursday is the 4th column");
        assertEquals(0, g.row(THU));
        assertEquals(6, g.column(THU.plusDays(3)), "Sunday is the last column");
        assertEquals(0, g.column(THU.plusDays(4)), "Monday starts a new row");
        assertEquals(1, g.row(THU.plusDays(4)));
    }

    @Test
    void cellsBeforeTheFirstDayAndAfterTheLastAreBlank() {
        CalendarGrid g = new CalendarGrid(THU, 30);
        assertNull(g.dateAt(0, 0), "Monday of the first week is before the range");
        assertEquals(THU, g.dateAt(0, 3));
        assertNull(g.dateAt(g.rows() - 1, 6), "the last row runs past day 30");
    }

    @Test
    void thirtyDaysFromThursdayNeedFiveRows() {
        assertEquals(5, new CalendarGrid(THU, 30).rows());
    }

    @Test
    void aMondayStartFillsTheFirstColumn() {
        LocalDate mon = LocalDate.of(2026, 11, 30);
        CalendarGrid g = new CalendarGrid(mon, 7);
        assertEquals(1, g.rows());
        assertEquals(mon, g.dateAt(0, 0));
    }

    /** Hours against a 4-hour limit, and the level expected. */
    @ParameterizedTest(name = "{0} h -> level {1}")
    @CsvSource({
            "0, 0",
            "0.5, 1",
            "1.5, 2",
            "2.5, 3",
            "3.5, 4",
            "4, 4",
            "4.1, 5"
    })
    void levelsAreQuartersOfTheLimitThenOver(double hours, int level) {
        assertEquals(level, CalendarGrid.level(hours, 4));
    }
}
