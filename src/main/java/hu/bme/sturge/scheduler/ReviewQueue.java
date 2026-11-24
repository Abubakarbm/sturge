package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * The cards due today, most urgent first, backed by a {@link PriorityQueue}.
 *
 * <p><b>Priority</b> = days overdue + deadline boost (see {@link DeadlineAnalyzer}).
 * A card that is a week late and a card whose exam is in eight days (boost 7) rank
 * about the same; a card due today for an exam tomorrow (boost 14) beats both.
 * New cards count as 0 days overdue, because their "due date" is only the day they
 * were created. Ties go to review cards before new ones (a half-learned card is the
 * one being forgotten), then to the earlier due date, then to the card id, so the order
 * is always the same for the same data.
 *
 * <p><b>Why a heap?</b> {@code poll()} returns the most urgent card in O(log n) and
 * Again can put a card back with {@code add()} in O(log n), without re-sorting the rest.
 *
 * <p><b>Why rebuild it for every session instead of saving it?</b> A heap only orders an
 * element when it is inserted. Card due dates and deadlines change between sessions, and
 * a {@code PriorityQueue} would not notice, so a saved queue would return stale orders.
 * Building it takes milliseconds.
 */
public final class ReviewQueue {

    private final Map<Flashcard, Integer> priority;
    private final PriorityQueue<Flashcard> heap;

    private ReviewQueue(Map<Flashcard, Integer> priority) {
        this.priority = priority;
        // Flashcard hashes on its immutable id, so it is a safe HashMap key.
        Comparator<Flashcard> order = Comparator
                .comparing((Flashcard c) -> priority.get(c), Comparator.reverseOrder())
                .thenComparing(Flashcard::isNew)               // false (review) before true (new)
                .thenComparing(Flashcard::getDueDate)
                .thenComparing(c -> c.getId().toString());
        this.heap = new PriorityQueue<>(Math.max(1, priority.size()), order);
        heap.addAll(priority.keySet());
    }

    /**
     * Collects every card due on or before {@code today}.
     *
     * @param subject only this subject's cards, or {@code null} for all subjects
     */
    public static ReviewQueue build(StudyLibrary library, LocalDate today, Subject subject) {
        Map<UUID, Integer> boosts = DeadlineAnalyzer.boostByTopic(library, today);
        List<Flashcard> cards = subject == null ? library.getAllCards() : library.getCards(subject);
        Map<Flashcard, Integer> priority = new HashMap<>();
        for (Flashcard c : cards) {
            if (!c.isDue(today)) continue;
            int overdue = c.isNew() ? 0 : (int) Math.max(0, -c.daysUntilDue(today));
            priority.put(c, overdue + boosts.getOrDefault(c.getTopicId(), 0));
        }
        return new ReviewQueue(priority);
    }

    /** Removes and returns the most urgent card, or {@code null} when none are left. */
    public Flashcard poll() {
        return heap.poll();
    }

    public Flashcard peek() {
        return heap.peek();
    }

    /**
     * Puts a card back, for example after Again in a study session. It keeps the
     * priority it was built with; a card not in the original build gets priority 0.
     */
    public void add(Flashcard card) {
        priority.putIfAbsent(card, 0);
        heap.add(card);
    }

    public int size() {
        return heap.size();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    /** The priority a card was ranked with; useful for tests and a future "why this card?" hint. */
    public int priorityOf(Flashcard card) {
        return priority.getOrDefault(card, 0);
    }

    /** A copy of the queue in priority order. The queue itself is unchanged. */
    public List<Flashcard> toOrderedList() {
        PriorityQueue<Flashcard> copy = new PriorityQueue<>(heap);
        List<Flashcard> out = new ArrayList<>(copy.size());
        while (!copy.isEmpty()) out.add(copy.poll());
        return out;
    }
}
