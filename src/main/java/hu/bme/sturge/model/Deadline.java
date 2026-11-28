package hu.bme.sturge.model;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A dated obligation: homework, midterm or exam.
 *
 * <p>It refers to the topics it covers by id rather than by object reference.
 * That keeps an exported deck self-contained and means deleting a topic never
 * leaves a deadline holding a stale object.
 */
public class Deadline extends StudyItem implements Schedulable {

    private static final long serialVersionUID = 1L;

    private DeadlineType type;
    private LocalDate dueDate;
    private double effortHours;
    private boolean completed;
    private final Set<UUID> topicIds = new HashSet<>();

    public Deadline(String title, DeadlineType type, LocalDate dueDate, double effortHours) {
        super(title);
        this.type = type;
        setDueDate(dueDate);
        setEffortHours(effortHours);
    }

    public DeadlineType getType() {
        return type;
    }

    public void setType(DeadlineType type) {
        this.type = type;
    }

    @Override
    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        if (dueDate == null) throw new IllegalArgumentException("Due date is required");
        this.dueDate = dueDate;
    }

    public double getEffortHours() {
        return effortHours;
    }

    public void setEffortHours(double effortHours) {
        if (effortHours <= 0) throw new IllegalArgumentException("Effort must be positive");
        this.effortHours = effortHours;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public void coverTopic(Topic topic) {
        topicIds.add(topic.getId());
    }

    public void uncoverTopic(Topic topic) {
        topicIds.remove(topic.getId());
    }

    /** Replaces the covered topics with exactly {@code topics} (used when a deadline is edited). */
    public void coverOnly(Collection<Topic> topics) {
        topicIds.clear();
        topics.forEach(this::coverTopic);
    }

    public boolean covers(Topic topic) {
        return topicIds.contains(topic.getId());
    }

    public Set<UUID> getTopicIds() {
        return Collections.unmodifiableSet(topicIds);
    }
}
