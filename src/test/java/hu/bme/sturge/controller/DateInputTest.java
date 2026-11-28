package hu.bme.sturge.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What the deadline dialog accepts, and the messages it gives for what it doesn't. */
class DateInputTest {

    /** Each row is typed text; all of them mean 3 December 2026. */
    @ParameterizedTest(name = "\"{0}\"")
    @CsvSource(delimiter = '|', value = {
            "2026-12-03",
            "2026-12-3",
            "2026.12.03.",
            "2026. 12. 03."
    })
    void acceptsIsoAndHungarianDates(String typed) {
        assertEquals(LocalDate.of(2026, 12, 3), DateInput.parseDate(typed));
    }

    /** Surrounding spaces are ignored. (A CsvSource row would trim them itself, so this is a plain test.) */
    @Test
    void ignoresSurroundingSpaces() {
        assertEquals(LocalDate.of(2026, 12, 3), DateInput.parseDate("  2026.12.03  "));
    }

    @Test
    void rejectsOtherFormatsWithAHint() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DateInput.parseDate("03/12/2026"));
        assertEquals("Use a date like 2026-12-03", e.getMessage());
    }

    @Test
    void rejectsDaysThatDoNotExist() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DateInput.parseDate("2026-02-30"));
        assertEquals("That day does not exist", e.getMessage());
    }

    @Test
    void hoursAcceptADecimalCommaOrDot() {
        assertEquals(1.5, DateInput.parseHours("1,5"), 1e-9);
        assertEquals(1.5, DateInput.parseHours("1.5"), 1e-9);
        assertEquals(3, DateInput.parseHours(" 3 "), 1e-9);
    }

    @Test
    void hoursMustBeAPositiveFiniteNumber() {
        assertThrows(IllegalArgumentException.class, () -> DateInput.parseHours("0"));
        assertThrows(IllegalArgumentException.class, () -> DateInput.parseHours("-2"));
        assertThrows(IllegalArgumentException.class, () -> DateInput.parseHours("three"));
        assertThrows(IllegalArgumentException.class, () -> DateInput.parseHours("NaN"));
        assertThrows(IllegalArgumentException.class, () -> DateInput.parseHours("Infinity"));
    }
}
