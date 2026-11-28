package hu.bme.sturge.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Invariants of the model root: hierarchy consistency, unique names, calendar ordering. */
class StudyLibraryTest {

    private StudyLibrary lib;
    private Subject analysis;
    private Topic series;
    private final LocalDate today = LocalDate.of(2026, 11, 1);

    @BeforeEach
    void setUp() {
        lib = new StudyLibrary();
        analysis = lib.addSubject("Analysis 2");
        series = lib.addTopic(analysis, "Power series");
    }

    @Test
    void renamingASubjectKeepsItFindableAsAMapKey() {
        Map<Subject, String> map = new HashMap<>();
        map.put(analysis, "x");
        lib.renameSubject(analysis, "Analysis II");
        assertEquals("x", map.get(analysis), "hash must not depend on the name");
        assertEquals(List.of(series), lib.getTopics(analysis));
    }

    @Test
    void duplicateSubjectNamesAreRejectedIgnoringCase() {
        assertThrows(IllegalArgumentException.class, () -> lib.addSubject("analysis 2"));
        assertThrows(IllegalArgumentException.class, () -> lib.addSubject("   "));
    }

    @Test
    void movingATopicChangesItsSubject() {
        Subject other = lib.addSubject("Probability");
        lib.moveTopic(series, analysis, other);
        assertTrue(lib.getTopics(analysis).isEmpty());
        assertEquals(other, lib.subjectOf(series).orElseThrow());
    }

    @Test
    void deletingATopicRemovesItFromDeadlines() {
        Deadline mid = new Deadline("Midterm", DeadlineType.MIDTERM, today.plusDays(5), 8);
        mid.coverTopic(series);
        lib.addDeadline(mid);
        lib.removeTopic(analysis, series);
        assertFalse(mid.covers(series));
    }

    @Test
    void deadlinesComeBackInDateOrder() {
        Deadline late = new Deadline("Exam", DeadlineType.EXAM, today.plusDays(30), 10);
        Deadline early = new Deadline("Homework", DeadlineType.HOMEWORK, today.plusDays(2), 3);
        Deadline past = new Deadline("Old", DeadlineType.OTHER, today.minusDays(1), 1);
        lib.addDeadline(late);
        lib.addDeadline(early);
        lib.addDeadline(past);
        assertEquals(List.of(early, late), lib.getUpcomingDeadlines(today, 10));
        assertEquals(List.of(early), lib.getDeadlines(today, today.plusDays(14)));
    }

    @Test
    void reschedulingMovesADeadlineInTheCalendar() {
        Deadline d = new Deadline("Homework", DeadlineType.HOMEWORK, today.plusDays(2), 3);
        lib.addDeadline(d);
        lib.rescheduleDeadline(d, today.plusDays(20));
        assertTrue(lib.getDeadlines(today, today.plusDays(14)).isEmpty());
        assertEquals(List.of(d), lib.getDeadlines(today, today.plusDays(30)));
    }

    @Test
    void containsNoticesDeletedItems() {
        Flashcard c = lib.addCard(series, "Q?", "A");
        assertTrue(lib.contains(c));
        lib.removeCard(c);
        assertFalse(lib.contains(c));
        lib.removeSubject(analysis);
        assertFalse(lib.contains(series), "deleting a subject removes its topics");
    }

    @Test
    void cardsKnowTheirTopic() {
        Flashcard c = lib.addCard(series, "Q?", "A");
        assertEquals(series, lib.topicOf(c).orElseThrow());
    }

    @Test
    void addingACardToAForeignTopicIsRejected() {
        Topic stray = new Topic("Not in the library");
        assertThrows(IllegalArgumentException.class, () -> lib.addCard(stray, "Q?", "A"));
    }

    @Test
    void movingToAnUnknownSubjectChangesNothing() {
        Subject stranger = new Subject("Elsewhere");
        assertThrows(IllegalArgumentException.class, () -> lib.moveTopic(series, analysis, stranger));
        assertEquals(List.of(series), lib.getTopics(analysis), "the topic must not be lost");
    }

    private StudySession sessionAt(int hour) {
        return new StudySession(today.atTime(hour, 0), Duration.ofMinutes(5), analysis, 3,
                Map.of(Rating.GOOD, 3));
    }

    @Test
    void sessionsComeBackNewestFirst() {
        StudySession morning = sessionAt(9);
        StudySession evening = sessionAt(20);
        lib.addSession(morning);
        lib.addSession(evening);
        assertEquals(List.of(evening, morning), lib.getSessions());
    }

    @Test
    void historyKeepsOnlyTheNewestSessions() {
        StudySession first = sessionAt(1);
        lib.addSession(first);
        for (int i = 0; i < StudyLibrary.MAX_SESSIONS; i++) lib.addSession(sessionAt(2));
        assertEquals(StudyLibrary.MAX_SESSIONS, lib.getSessions().size());
        assertFalse(lib.getSessions().contains(first), "the oldest session was dropped");
    }

    @Test
    void sessionKeepsTheSubjectNameAfterARename() {
        StudySession s = sessionAt(9);
        lib.renameSubject(analysis, "Analysis II");
        assertEquals("Analysis 2", s.getSubjectName(), "history shows the name it had at the time");
    }

    @Test
    void negativeSessionLengthIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> lib.setSessionLength(-5));
        lib.setSessionLength(0);
        assertEquals(0, lib.getSessionLength(), "0 means all due cards");
    }

    @Test
    void dailyLimitMustBeARealNumberOfHours() {
        assertThrows(IllegalArgumentException.class, () -> lib.setDailyLimitHours(0));
        assertThrows(IllegalArgumentException.class, () -> lib.setDailyLimitHours(25));
        lib.setDailyLimitHours(5.5);
        assertEquals(5.5, lib.getDailyLimitHours(), 1e-9);
    }

    @Test
    void coverOnlyReplacesTheTopicsOfADeadline() {
        Topic other = lib.addTopic(analysis, "Taylor series");
        Deadline d = new Deadline("Midterm", DeadlineType.MIDTERM, today.plusDays(5), 8);
        d.coverTopic(series);
        d.coverOnly(List.of(other));
        assertFalse(d.covers(series));
        assertTrue(d.covers(other));
    }

    @Test
    void onlyCardsDueTodayOrEarlierAreDue() {
        Flashcard a = series.addCard("Radius of convergence?", "1 / limsup |a_n|^(1/n)");
        Flashcard b = series.addCard("Taylor series of e^x?", "Σ x^n / n!");
        a.setDueDate(today.minusDays(1));
        b.setDueDate(today.plusDays(1));
        assertEquals(List.of(a), lib.getDueCards(today));
    }
}
