package hu.bme.sturge.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Common base of everything the student creates: subjects, topics, cards and deadlines.
 *
 * <p>Identity is an immutable {@link UUID}. {@code equals} and {@code hashCode} use only the id,
 * so renaming an item never breaks a {@code HashMap} or {@code HashSet} that contains it.
 */
public abstract class StudyItem implements Serializable {

    private static final long serialVersionUID = 1L;

    private final UUID id;
    private final LocalDate created;
    private String name;

    protected StudyItem(String name) {
        this.id = UUID.randomUUID();
        this.created = LocalDate.now();
        setName(name);
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getCreated() {
        return created;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be empty");
        }
        this.name = name.strip();
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return id.equals(((StudyItem) o).id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(id);
    }

    /** JTree and JComboBox display items through toString, so it returns the plain name. */
    @Override
    public String toString() {
        return name;
    }
}
