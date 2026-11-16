package hu.bme.sturge.model;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * One review of one card: when it happened, how it was rated, and the interval it produced.
 * A record is immutable, which is exactly right for history entries.
 */
public record ReviewLog(LocalDate date, Rating rating, int intervalDays, double easeFactor)
        implements Serializable {
}
