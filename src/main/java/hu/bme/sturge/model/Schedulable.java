package hu.bme.sturge.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Something that falls due on a date. Implemented by {@link Flashcard} (next review)
 * and {@link Deadline} (submission or exam date), so the scheduler and the calendar
 * views can treat both the same way.
 */
public interface Schedulable {

    LocalDate getDueDate();

    /** True when the item is due on or before {@code today}. */
    default boolean isDue(LocalDate today) {
        return !getDueDate().isAfter(today);
    }

    /** Days from {@code today} to the due date; negative when it has already passed. */
    default long daysUntilDue(LocalDate today) {
        return ChronoUnit.DAYS.between(today, getDueDate());
    }
}
