package hu.bme.sturge.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A question–answer pair. Besides its text it carries the scheduling state that
 * the SM-2 and Leitner schedulers read and write.
 */
public class Flashcard extends StudyItem implements Schedulable {

    private static final long serialVersionUID = 1L;

    public static final double DEFAULT_EASE = 2.5;

    private final UUID topicId;
    private String question;
    private String answer;

    // Scheduling state (written by a Scheduler, never by the view).
    private double easeFactor = DEFAULT_EASE;
    private int repetitions;
    private int intervalDays;
    private int leitnerBox = 1;
    private LocalDate dueDate;
    private final List<ReviewLog> history = new ArrayList<>();

    public Flashcard(Topic topic, String question, String answer) {
        super(shorten(question));
        this.topicId = topic.getId();
        setQuestion(question);
        setAnswer(answer);
        this.dueDate = LocalDate.now();
    }

    private static String shorten(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Question must not be empty");
        }
        String s = text.strip().replaceAll("\\s+", " ");
        return s.length() <= 60 ? s : s.substring(0, 59) + "…";
    }

    public UUID getTopicId() {
        return topicId;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        setName(shorten(question));
        this.question = question.strip();
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        if (answer == null || answer.isBlank()) {
            throw new IllegalArgumentException("Answer must not be empty");
        }
        this.answer = answer.strip();
    }

    @Override
    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public double getEaseFactor() {
        return easeFactor;
    }

    public void setEaseFactor(double easeFactor) {
        this.easeFactor = easeFactor;
    }

    public int getRepetitions() {
        return repetitions;
    }

    public void setRepetitions(int repetitions) {
        this.repetitions = repetitions;
    }

    public int getIntervalDays() {
        return intervalDays;
    }

    public void setIntervalDays(int intervalDays) {
        this.intervalDays = intervalDays;
    }

    public int getLeitnerBox() {
        return leitnerBox;
    }

    public void setLeitnerBox(int leitnerBox) {
        this.leitnerBox = leitnerBox;
    }

    /** A card that has never been reviewed. */
    public boolean isNew() {
        return history.isEmpty();
    }

    public void addReview(ReviewLog log) {
        history.add(log);
    }

    public List<ReviewLog> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /** Forgets all learning progress; the card becomes new and due today. */
    public void resetProgress() {
        easeFactor = DEFAULT_EASE;
        repetitions = 0;
        intervalDays = 0;
        leitnerBox = 1;
        dueDate = LocalDate.now();
        history.clear();
    }
}
