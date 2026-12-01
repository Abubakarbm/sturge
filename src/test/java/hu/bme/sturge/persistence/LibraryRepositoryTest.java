package hu.bme.sturge.persistence;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.SchedulerType;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Saving and loading the whole library. Every test works in its own temporary folder,
 * so the real {@code ~/.sturge} is never touched.
 */
class LibraryRepositoryTest {

    private Path dir;
    private Path file;
    private LibraryRepository repo;
    private StudyLibrary lib;
    private Subject analysis;
    private Topic series;
    private Flashcard card;
    private final LocalDate day = LocalDate.of(2026, 11, 20);

    @BeforeEach
    void setUp() throws IOException {
        dir = Files.createTempDirectory("sturge-test");
        file = dir.resolve("sub").resolve("library.sfg"); // folder doesn't exist yet: save must create it
        repo = new LibraryRepository(file);

        lib = new StudyLibrary();
        analysis = lib.addSubject("Analysis 2");
        analysis.setCode("BMETE90AX10");
        series = lib.addTopic(analysis, "Power series");
        series.setNotes("Radius of convergence: 1 / limsup |a_n|^(1/n)");
        card = lib.addCard(series, "Ratio test?", "lim |a(n+1)/a(n)| < 1");
        card.setEaseFactor(2.36);
        card.setIntervalDays(6);
        card.setRepetitions(2);
        card.setDueDate(day.plusDays(6));
        card.addReview(new ReviewLog(day, Rating.GOOD, 6, 2.36));
        Deadline exam = new Deadline("Midterm", DeadlineType.EXAM, day.plusDays(10), 8);
        exam.coverTopic(series);
        lib.addDeadline(exam);
        lib.setSchedulerType(SchedulerType.LEITNER);
        lib.setDailyLimitHours(3.5);
    }

    @AfterEach
    void cleanUp() throws IOException {
        try (Stream<Path> all = Files.walk(dir)) {
            all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void noFileMeansFirstRun() throws Exception {
        assertTrue(repo.load().isEmpty());
    }

    @Test
    void roundTripKeepsEverything() throws Exception {
        repo.save(lib);
        StudyLibrary back = repo.load().orElseThrow();

        Subject s = back.getSubjects().get(0);
        assertEquals("Analysis 2", s.getName());
        assertEquals("BMETE90AX10", s.getCode());
        Topic t = back.getTopics(s).get(0);
        assertEquals(series.getNotes(), t.getNotes());
        Flashcard c = t.getCards().get(0);
        assertEquals(card.getQuestion(), c.getQuestion());
        assertEquals(2.36, c.getEaseFactor(), 1e-9);
        assertEquals(6, c.getIntervalDays());
        assertEquals(day.plusDays(6), c.getDueDate());
        assertEquals(card.getHistory(), c.getHistory());
        assertEquals(SchedulerType.LEITNER, back.getSchedulerType());
        assertEquals(3.5, back.getDailyLimitHours(), 1e-9);
    }

    @Test
    void loadedObjectsStillWorkAsMapKeys() throws Exception {
        repo.save(lib);
        StudyLibrary back = repo.load().orElseThrow();
        Subject s = back.getSubjects().get(0);
        // getTopics looks the subject up in a LinkedHashMap: this only works if hashCode
        // and equals give the same answers after deserialization.
        assertEquals(1, back.getTopics(s).size());
        back.renameSubject(s, "Analysis II");
        assertEquals(1, back.getTopics(s).size());
        assertEquals(s, back.subjectOf(back.getTopics(s).get(0)).orElseThrow());
    }

    @Test
    void deadlinesStillPointAtTheirTopics() throws Exception {
        repo.save(lib);
        StudyLibrary back = repo.load().orElseThrow();
        Deadline d = back.getAllDeadlines().get(0);
        Topic t = back.getTopics(back.getSubjects().get(0)).get(0);
        assertTrue(d.covers(t));
        assertEquals(List.of(d), back.getDeadlines(day, day.plusDays(30)));
    }

    @Test
    void savingTwiceReplacesTheFileAndLeavesNoTemporaryFiles() throws Exception {
        repo.save(lib);
        lib.addSubject("Physics");
        repo.save(lib);
        assertEquals(2, repo.load().orElseThrow().getSubjects().size());
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void aRandomFileIsRejectedWithAClearMessage() throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "hello, this is not a library");
        CorruptFileException e = assertThrows(CorruptFileException.class, () -> repo.load());
        assertTrue(e.getMessage().contains("damaged"), e.getMessage());
    }

    @Test
    void aTruncatedFileIsRejected() throws Exception {
        repo.save(lib);
        byte[] bytes = Files.readAllBytes(file);
        Files.write(file, java.util.Arrays.copyOf(bytes, bytes.length / 2));
        assertThrows(CorruptFileException.class, () -> repo.load());
    }

    @Test
    void aDeckIsNotALibrary() throws Exception {
        DeckFile.write(DeckFile.snapshot(lib, analysis, false), file);
        CorruptFileException e = assertThrows(CorruptFileException.class, () -> repo.load());
        assertTrue(e.getMessage().contains("not a Sturge library"), e.getMessage());
    }

    @Test
    void quarantineMovesTheBrokenFileAside() throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "garbage");
        Path kept = repo.quarantine();
        assertFalse(Files.exists(file));
        assertTrue(Files.exists(kept));
        assertTrue(kept.getFileName().toString().startsWith("library.sfg.broken-"));
        assertTrue(repo.load().isEmpty(), "after quarantine the app starts fresh");
    }
}
