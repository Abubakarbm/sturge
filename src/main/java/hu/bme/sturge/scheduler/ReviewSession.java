package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * One study session in progress: which card is showing, what happens when it is rated,
 * and what comes next. It has no Swing code, so the whole review flow is unit-tested,
 * and the study screen only displays what this class decides.
 *
 * <p><b>Two sources of cards.</b>
 * <ul>
 *   <li>The {@link ReviewQueue}: due cards not yet seen this session, most urgent first.
 *       At most {@code limit} of them are taken, which is the session length.</li>
 *   <li>A relearning line ({@link ArrayDeque}, first in first out) of cards rated Again.
 *       Each must come back in this session, but not immediately: showing it straight
 *       away would test short-term memory, not recall. It waits until
 *       {@link #RELEARN_GAP} other cards have been shown, or until nothing else is left.</li>
 * </ul>
 * A card rated Again therefore keeps returning until it is answered Hard, Good or Easy.
 * Relearned cards do not count towards the limit; the limit is about new material.
 */
public final class ReviewSession {

    /** Cards shown in between before an Again card returns. */
    public static final int RELEARN_GAP = 3;

    /** A card waiting to be relearned, and the step number from which it may be shown. */
    private record Pending(Flashcard card, int fromStep) {
    }

    private final ReviewQueue queue;
    private final Scheduler scheduler;
    private final LocalDate today;
    private final int limit;
    private final Subject subject;
    private final LocalDateTime started;

    private final Deque<Pending> relearn = new ArrayDeque<>();
    private final Set<Flashcard> seen = new HashSet<>();     // shown at least once
    private final Set<Flashcard> answered = new HashSet<>(); // rated at least once
    private final Map<Rating, Integer> ratings = new EnumMap<>(Rating.class);

    private int taken;     // cards taken from the queue so far
    private int step;      // cards shown so far, including repeats
    private Flashcard current;

    /**
     * @param limit   how many due cards to take from the queue; 0 means all of them
     * @param subject the subject studied, or {@code null} for all subjects
     */
    public ReviewSession(ReviewQueue queue, Scheduler scheduler, LocalDate today, int limit,
                         Subject subject, LocalDateTime started) {
        if (limit < 0) throw new IllegalArgumentException("Limit cannot be negative");
        this.queue = queue;
        this.scheduler = scheduler;
        this.today = today;
        this.limit = limit == 0 ? Integer.MAX_VALUE : limit;
        this.subject = subject;
        this.started = started;
        advance();
    }

    /** The card to show now, or {@code null} once the session is finished. */
    public Flashcard current() {
        return current;
    }

    public boolean isFinished() {
        return current == null;
    }

    /**
     * Rates the current card: the scheduler reschedules it and logs the review, then the
     * session moves on. Again puts the card in the relearning line.
     */
    public ScheduleResult rate(Rating rating) {
        if (current == null) throw new IllegalStateException("The session is finished");
        ScheduleResult result = scheduler.review(current, rating, today);
        ratings.merge(rating, 1, Integer::sum);
        answered.add(current);
        if (rating.isLapse()) {
            relearn.addLast(new Pending(current, step + RELEARN_GAP));
        }
        advance();
        return result;
    }

    /** The interval each answer would give the current card, for the button labels. */
    public int previewDays(Rating rating) {
        return scheduler.preview(current, rating, today).intervalDays();
    }

    /** Chooses the next card. The order of the checks is the whole policy. */
    private void advance() {
        boolean freshLeft = taken < limit && !queue.isEmpty();
        Pending waiting = relearn.peekFirst();
        if (waiting != null && (waiting.fromStep() <= step || !freshLeft)) {
            current = relearn.pollFirst().card();     // an Again card whose wait is over
        } else if (freshLeft) {
            current = queue.poll();                   // the most urgent unseen due card
            taken++;
        } else {
            current = null;                           // nothing left: finished
            return;
        }
        seen.add(current);
        step++;
    }

    // ------------------------------------------------------------- progress

    /** Cards finished for this session: seen, and not waiting to be relearned. */
    public int done() {
        int waiting = relearn.size() + (current == null ? 0 : 1);
        return seen.size() - waiting;
    }

    /** Cards still to show, including the current one and any Again cards waiting. */
    public int remaining() {
        int fresh = (int) Math.min((long) limit - taken, queue.size());
        return (current == null ? 0 : 1) + relearn.size() + Math.max(0, fresh);
    }

    public int answers() {
        return ratings.values().stream().mapToInt(Integer::intValue).sum();
    }

    public Subject getSubject() {
        return subject;
    }

    /**
     * The record of this session for the history. Can be called early, when the student
     * ends the session before the last card: only what was answered is recorded.
     */
    public StudySession toRecord(LocalDateTime ended) {
        Duration length = Duration.between(started, ended);
        return new StudySession(started, length.isNegative() ? Duration.ZERO : length, subject,
                answered.size(), ratings);
    }
}
