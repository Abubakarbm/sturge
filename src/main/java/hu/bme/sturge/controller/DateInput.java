package hu.bme.sturge.controller;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns what the student types into a date or a number of hours, or explains what is wrong.
 *
 * <p>Accepted dates: ISO {@code 2026-12-03}, and the Hungarian style {@code 2026.12.03.}
 * (with or without spaces and the final dot), since BME students write dates that way.
 * Kept separate from the dialog so the rules are unit-tested without a window.
 */
public final class DateInput {

    private static final Pattern DATE = Pattern.compile("(\\d{4})\\s*[-.]\\s*(\\d{1,2})\\s*[-.]\\s*(\\d{1,2})\\.?");

    private DateInput() {
    }

    public static LocalDate parseDate(String text) {
        Matcher m = DATE.matcher(text == null ? "" : text.strip());
        if (!m.matches()) throw new IllegalArgumentException("Use a date like 2026-12-03");
        try {
            return LocalDate.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)));
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("That day does not exist");   // e.g. 2026-02-30
        }
    }

    /** Hours of effort: a positive number, with a dot or a comma as decimal separator. */
    public static double parseHours(String text) {
        try {
            double h = Double.parseDouble(text == null ? "" : text.strip().replace(',', '.'));
            // parseDouble also accepts "NaN" and "Infinity", which no comparison below would catch.
            if (!Double.isFinite(h)) throw new NumberFormatException();
            if (h <= 0) throw new IllegalArgumentException("Effort must be more than 0 hours");
            if (h > 500) throw new IllegalArgumentException("Effort must be at most 500 hours");
            return h;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Effort must be a number of hours, like 3 or 1.5");
        }
    }
}
