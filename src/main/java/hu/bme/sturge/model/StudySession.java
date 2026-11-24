package hu.bme.sturge.model;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * The record of one finished study session, kept for the History screen.
 *
 * <p>Immutable: a session is created once, when it ends, and never changes afterwards.
 * It stores the subject's name as well as its id, so the history still reads correctly
 * after a subject is renamed or deleted.
 */
public final class StudySession implements Serializable {

    private static final long serialVersionUID = 1L;

    private final UUID id = UUID.randomUUID();
    private final LocalDateTime started;
    private final long seconds;
    private final UUID subjectId;      // null = all subjects
    private final String subjectName;  // "All subjects" when subjectId is null
    private final int cards;           // distinct cards studied
    private final EnumMap<Rating, Integer> ratings;

    public StudySession(LocalDateTime started, Duration length, Subject subject,
                        int cards, Map<Rating, Integer> ratings) {
        if (started == null || length == null || length.isNegative()) {
            throw new IllegalArgumentException("A session needs a start time and a non-negative length");
        }
        this.started = started;
        this.seconds = length.getSeconds();
        this.subjectId = subject == null ? null : subject.getId();
        this.subjectName = subject == null ? "All subjects" : subject.getName();
        this.cards = cards;
        // EnumMap: an array indexed by the enum's ordinal, so it is compact and always in
        // Again, Hard, Good, Easy order. The defensive copy keeps the session immutable.
        this.ratings = new EnumMap<>(Rating.class);
        for (Rating r : Rating.values()) this.ratings.put(r, ratings.getOrDefault(r, 0));
    }

    public UUID getId() {
        return id;
    }

    public LocalDateTime getStarted() {
        return started;
    }

    public Duration getLength() {
        return Duration.ofSeconds(seconds);
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public int getCards() {
        return cards;
    }

    /** Every rating given, including repeats of the same card after Again. */
    public int getReviews() {
        return ratings.values().stream().mapToInt(Integer::intValue).sum();
    }

    public int count(Rating r) {
        return ratings.get(r);
    }

    public Map<Rating, Integer> getRatings() {
        return Collections.unmodifiableMap(ratings);
    }

    /** Share of answers that were not Again, from 0 to 1. A session with no answers counts as 0. */
    public double getAccuracy() {
        int total = getReviews();
        return total == 0 ? 0 : 1.0 - (double) count(Rating.AGAIN) / total;
    }
}
