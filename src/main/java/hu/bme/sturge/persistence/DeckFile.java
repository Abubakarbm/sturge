package hu.bme.sturge.persistence;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sharing a subject as a {@code .sdeck} file (use cases UC10 and UC11).
 *
 * <p><b>A deck is plain data, not the live objects.</b> Exporting copies a subject into three
 * small records ({@link Deck}, {@link DeckTopic}, {@link DeckCard}); importing builds brand-new
 * subjects, topics and cards from them through the library's normal methods. So:
 * <ul>
 *   <li>every imported item gets a fresh id: importing the same deck twice can never clash;</li>
 *   <li>the library's rules (unique subject names, non-empty questions) apply to imports too;</li>
 *   <li>the file holds no deadlines or settings, only shareable study material.</li>
 * </ul>
 */
public final class DeckFile {

    static final String TAG = "STURGE-DECK";
    static final int VERSION = 1;

    private DeckFile() {
    }

    /** A whole exported subject. */
    public record Deck(String subjectName, String code, boolean withProgress, List<DeckTopic> topics)
            implements Serializable {
        public int cardCount() {
            return topics.stream().mapToInt(t -> t.cards().size()).sum();
        }
    }

    public record DeckTopic(String name, String notes, List<DeckCard> cards) implements Serializable {
    }

    /** One card. When exported without progress, only question and answer are filled. */
    public record DeckCard(String question, String answer, double ease, int repetitions, int interval,
                           int box, LocalDate due, List<ReviewLog> history) implements Serializable {
    }

    /** What an import did, for the status line. */
    public record ImportResult(Subject subject, int topics, int cards) {
    }

    // ----------------------------------------------------------------- export

    /**
     * Copies a subject into a {@link Deck}. With {@code withProgress} false the cards are
     * exported as new: a classmate starts learning them from scratch.
     */
    public static Deck snapshot(StudyLibrary library, Subject subject, boolean withProgress) {
        List<DeckTopic> topics = new ArrayList<>();
        for (Topic t : library.getTopics(subject)) {
            List<DeckCard> cards = new ArrayList<>();
            for (Flashcard c : t.getCards()) {
                cards.add(withProgress
                        ? new DeckCard(c.getQuestion(), c.getAnswer(), c.getEaseFactor(), c.getRepetitions(),
                        c.getIntervalDays(), c.getLeitnerBox(), c.getDueDate(), new ArrayList<>(c.getHistory()))
                        : new DeckCard(c.getQuestion(), c.getAnswer(), Flashcard.DEFAULT_EASE, 0, 0, 1, null,
                        new ArrayList<>()));
            }
            topics.add(new DeckTopic(t.getName(), t.getNotes(), cards));
        }
        return new Deck(subject.getName(), subject.getCode(), withProgress, topics);
    }

    public static void write(Deck deck, Path file) throws IOException {
        SerialIO.writeAtomically(file, TAG, VERSION, deck);
    }

    // ----------------------------------------------------------------- import

    public static Deck read(Path file) throws CorruptFileException {
        try {
            return SerialIO.read(file, TAG, VERSION, Deck.class);
        } catch (IOException e) {
            throw new CorruptFileException("The deck could not be read: " + e.getMessage(), e);
        }
    }

    /** Adds the deck as a new subject called {@code name} (use {@link #freeName} to avoid a clash). */
    public static ImportResult addAsNew(StudyLibrary library, Deck deck, String name) {
        Subject s = library.addSubject(name);
        s.setCode(deck.code());
        int cards = 0;
        for (DeckTopic dt : deck.topics()) {
            Topic t = library.addTopic(s, dt.name());
            t.setNotes(dt.notes());
            for (DeckCard dc : dt.cards()) {
                add(library, t, dc);
                cards++;
            }
        }
        return new ImportResult(s, deck.topics().size(), cards);
    }

    /**
     * Merges the deck into an existing subject. A topic with the same name receives the deck's
     * cards; others are added as new topics. A card whose question is already in that topic is
     * skipped, so merging the same deck twice adds nothing the second time.
     */
    public static ImportResult mergeInto(StudyLibrary library, Deck deck, Subject target) {
        int newTopics = 0, cards = 0;
        for (DeckTopic dt : deck.topics()) {
            Topic t = library.getTopics(target).stream()
                    .filter(x -> x.getName().equalsIgnoreCase(dt.name())).findFirst().orElse(null);
            if (t == null) {
                t = library.addTopic(target, dt.name());
                t.setNotes(dt.notes());
                newTopics++;
            }
            Set<String> known = new HashSet<>();
            t.getCards().forEach(c -> known.add(normalise(c.getQuestion())));
            for (DeckCard dc : dt.cards()) {
                if (known.add(normalise(dc.question()))) {
                    add(library, t, dc);
                    cards++;
                }
            }
        }
        return new ImportResult(target, newTopics, cards);
    }

    /** "Analysis 2" if free, else "Analysis 2 (2)", "Analysis 2 (3)" … */
    public static String freeName(StudyLibrary library, String name) {
        if (!taken(library, name)) return name;
        for (int i = 2; ; i++) {
            String candidate = name + " (" + i + ")";
            if (!taken(library, candidate)) return candidate;
        }
    }

    private static boolean taken(StudyLibrary library, String name) {
        return library.getSubjects().stream().anyMatch(s -> s.getName().equalsIgnoreCase(name.strip()));
    }

    private static void add(StudyLibrary library, Topic t, DeckCard dc) {
        Flashcard c = library.addCard(t, dc.question(), dc.answer());
        if (dc.due() == null) return; // exported without progress: stays a new card, due today
        c.setEaseFactor(dc.ease());
        c.setRepetitions(dc.repetitions());
        c.setIntervalDays(dc.interval());
        c.setLeitnerBox(dc.box());
        c.setDueDate(dc.due());
        dc.history().forEach(c::addReview);
    }

    private static String normalise(String question) {
        return question.strip().replaceAll("\\s+", " ").toLowerCase();
    }
}
