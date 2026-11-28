package hu.bme.sturge.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Root of the whole data model. Everything the student owns hangs off this one object,
 * so saving the application is a single {@code writeObject(library)} call.
 *
 * <p>The collections are private; callers get read-only views and change data
 * through methods, so the invariants below cannot be broken from outside:
 * <ul>
 *   <li>subject names are unique (case-insensitive);</li>
 *   <li>every deadline sits in the calendar under its own due date.</li>
 * </ul>
 */
public class StudyLibrary implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Subject → its topics. Declared as a {@code Map} (a {@code HashMap} in behaviour);
     * the {@code LinkedHashMap} implementation additionally keeps the order subjects
     * were created in, which is the order the sidebar tree shows them.
     */
    private final Map<Subject, List<Topic>> topics = new LinkedHashMap<>();

    /** Calendar of deadlines, sorted by date so range queries are cheap ({@code subMap}). */
    private final TreeMap<LocalDate, List<Deadline>> calendar = new TreeMap<>();

    /** Which algorithm schedules reviews. Saved with the library, so the choice persists. */
    private SchedulerType schedulerType = SchedulerType.SM2;

    /** Cards per session offered by default; 0 means "all due cards". */
    private int sessionLength = 20;

    /** Hours of study a day the student considers manageable; days above it get a warning. */
    private double dailyLimitHours = 4;

    /** How many finished sessions the history keeps; older ones are dropped first. */
    public static final int MAX_SESSIONS = 500;

    /**
     * Finished sessions by id, oldest first. A {@code LinkedHashMap} keeps insertion order
     * (so "newest first" is just the reverse) and still finds a session by id in O(1).
     */
    private final LinkedHashMap<UUID, StudySession> sessions = new LinkedHashMap<>();

    // --------------------------------------------------------------- settings

    public SchedulerType getSchedulerType() {
        return schedulerType;
    }

    public void setSchedulerType(SchedulerType type) {
        if (type == null) throw new IllegalArgumentException("Scheduler type is required");
        this.schedulerType = type;
    }

    public int getSessionLength() {
        return sessionLength;
    }

    public void setSessionLength(int cards) {
        if (cards < 0) throw new IllegalArgumentException("Session length cannot be negative");
        this.sessionLength = cards;
    }

    public double getDailyLimitHours() {
        return dailyLimitHours;
    }

    public void setDailyLimitHours(double hours) {
        if (hours <= 0 || hours > 24) throw new IllegalArgumentException("Daily limit must be between 0 and 24 hours");
        this.dailyLimitHours = hours;
    }

    // ---------------------------------------------------------------- sessions

    /** Records a finished session, dropping the oldest once there are more than {@link #MAX_SESSIONS}. */
    public void addSession(StudySession session) {
        sessions.put(session.getId(), session);
        // The first key of a LinkedHashMap is the oldest entry, so trimming is O(1) per entry.
        var oldest = sessions.keySet().iterator();
        while (sessions.size() > MAX_SESSIONS) {
            oldest.next();
            oldest.remove();
        }
    }

    /** All recorded sessions, newest first. */
    public List<StudySession> getSessions() {
        List<StudySession> list = new ArrayList<>(sessions.values());
        Collections.reverse(list);
        return list;
    }

    // ---------------------------------------------------------------- subjects

    public Subject addSubject(String name) {
        requireUniqueName(name, null);
        Subject s = new Subject(name);
        topics.put(s, new ArrayList<>());
        return s;
    }

    public void renameSubject(Subject subject, String newName) {
        requireUniqueName(newName, subject);
        subject.setName(newName); // safe: the map key's hash does not depend on the name
    }

    public void removeSubject(Subject subject) {
        List<Topic> removed = topics.remove(subject);
        if (removed != null) {
            removed.forEach(this::forgetTopicInDeadlines);
        }
    }

    public List<Subject> getSubjects() {
        return List.copyOf(topics.keySet());
    }

    private void requireUniqueName(String name, Subject except) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be empty");
        }
        for (Subject s : topics.keySet()) {
            if (!s.equals(except) && s.getName().equalsIgnoreCase(name.strip())) {
                throw new IllegalArgumentException("A subject named \"" + name.strip() + "\" already exists");
            }
        }
    }

    // ------------------------------------------------------------------ topics

    public Topic addTopic(Subject subject, String name) {
        Topic t = new Topic(name);
        topicList(subject).add(t);
        return t;
    }

    public void removeTopic(Subject subject, Topic topic) {
        if (topicList(subject).remove(topic)) {
            forgetTopicInDeadlines(topic);
        }
    }

    public void renameTopic(Topic topic, String newName) {
        requireKnown(topic);
        topic.setName(newName);
    }

    public void moveTopic(Topic topic, Subject from, Subject to) {
        if (from.equals(to)) return;
        topicList(to); // fail before removing anything if the target is unknown
        if (!topicList(from).remove(topic)) {
            throw new IllegalArgumentException("Topic does not belong to " + from);
        }
        topicList(to).add(topic);
    }

    public List<Topic> getTopics(Subject subject) {
        return Collections.unmodifiableList(topicList(subject));
    }

    public Optional<Topic> findTopic(UUID id) {
        return topics.values().stream().flatMap(List::stream)
                .filter(t -> t.getId().equals(id)).findFirst();
    }

    public Optional<Subject> subjectOf(Topic topic) {
        return topics.entrySet().stream()
                .filter(e -> e.getValue().contains(topic))
                .map(Map.Entry::getKey).findFirst();
    }

    /**
     * True if {@code item} is still part of this library. Views use it after a delete
     * to notice that the thing they are showing no longer exists.
     */
    public boolean contains(StudyItem item) {
        if (item instanceof Subject s) return topics.containsKey(s);
        if (item instanceof Topic t) return subjectOf(t).isPresent();
        if (item instanceof Flashcard c) return topicOf(c).map(t -> t.getCards().contains(c)).orElse(false);
        if (item instanceof Deadline d) return getAllDeadlines().contains(d);
        return false;
    }

    private List<Topic> topicList(Subject subject) {
        List<Topic> list = topics.get(subject);
        if (list == null) throw new IllegalArgumentException("Unknown subject: " + subject);
        return list;
    }

    private void forgetTopicInDeadlines(Topic topic) {
        calendar.values().forEach(list -> list.forEach(d -> d.uncoverTopic(topic)));
    }

    // ------------------------------------------------------------------- cards

    public Flashcard addCard(Topic topic, String question, String answer) {
        requireKnown(topic);
        return topic.addCard(question, answer);
    }

    public void removeCard(Flashcard card) {
        topicOf(card).ifPresent(t -> t.removeCard(card));
    }

    /** The topic a card belongs to. A card stores its topic's id, so this is a lookup. */
    public Optional<Topic> topicOf(Flashcard card) {
        return findTopic(card.getTopicId());
    }

    private void requireKnown(Topic topic) {
        if (subjectOf(topic).isEmpty()) {
            throw new IllegalArgumentException("Topic is not in this library: " + topic);
        }
    }

    public List<Flashcard> getCards(Subject subject) {
        return topicList(subject).stream().flatMap(t -> t.getCards().stream())
                .collect(Collectors.toList());
    }

    public List<Flashcard> getAllCards() {
        return topics.values().stream().flatMap(List::stream)
                .flatMap(t -> t.getCards().stream()).collect(Collectors.toList());
    }

    public List<Flashcard> getDueCards(LocalDate today) {
        return getAllCards().stream().filter(c -> c.isDue(today)).collect(Collectors.toList());
    }

    // --------------------------------------------------------------- deadlines

    public void addDeadline(Deadline d) {
        calendar.computeIfAbsent(d.getDueDate(), k -> new ArrayList<>()).add(d);
    }

    public void removeDeadline(Deadline d) {
        List<Deadline> day = calendar.get(d.getDueDate());
        if (day != null && day.remove(d) && day.isEmpty()) {
            calendar.remove(d.getDueDate());
        }
    }

    /** Moves a deadline to a new date, keeping the calendar keyed correctly. */
    public void rescheduleDeadline(Deadline d, LocalDate newDate) {
        removeDeadline(d);
        d.setDueDate(newDate);
        addDeadline(d);
    }

    public List<Deadline> getAllDeadlines() {
        return calendar.values().stream().flatMap(List::stream).collect(Collectors.toList());
    }

    /** Deadlines from {@code from} to {@code to}, both inclusive, in date order. */
    public List<Deadline> getDeadlines(LocalDate from, LocalDate to) {
        NavigableMap<LocalDate, List<Deadline>> range = calendar.subMap(from, true, to, true);
        return range.values().stream().flatMap(List::stream).collect(Collectors.toList());
    }

    /** Open deadlines on or after {@code today}, nearest first. */
    public List<Deadline> getUpcomingDeadlines(LocalDate today, int limit) {
        return calendar.tailMap(today, true).values().stream().flatMap(List::stream)
                .filter(d -> !d.isCompleted()).limit(limit).collect(Collectors.toList());
    }
}
