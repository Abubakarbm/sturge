package hu.bme.sturge.persistence;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exporting a subject as a .sdeck file and importing it again. */
class DeckFileTest {

    private Path file;
    private StudyLibrary lib;
    private Subject analysis;
    private Flashcard learned;
    private final LocalDate day = LocalDate.of(2026, 11, 20);

    @BeforeEach
    void setUp() throws IOException {
        file = Files.createTempFile("deck", ".sdeck");
        lib = new StudyLibrary();
        analysis = lib.addSubject("Analysis 2");
        Topic series = lib.addTopic(analysis, "Power series");
        Topic integrals = lib.addTopic(analysis, "Integrals");
        learned = lib.addCard(series, "Ratio test?", "lim |a(n+1)/a(n)| < 1");
        learned.setIntervalDays(15);
        learned.setDueDate(day.plusDays(15));
        learned.addReview(new ReviewLog(day, Rating.EASY, 15, 2.6));
        lib.addCard(series, "Root test?", "limsup |a(n)|^(1/n) < 1");
        lib.addCard(integrals, "d/dx of integral from a to x?", "f(x)");
    }

    @AfterEach
    void cleanUp() throws IOException {
        Files.deleteIfExists(file);
    }

    private DeckFile.Deck roundTrip(boolean withProgress) throws Exception {
        DeckFile.write(DeckFile.snapshot(lib, analysis, withProgress), file);
        return DeckFile.read(file);
    }

    @Test
    void cardsOnlyExportArrivesAsNewCards() throws Exception {
        DeckFile.Deck deck = roundTrip(false);
        assertEquals(3, deck.cardCount());
        StudyLibrary friend = new StudyLibrary();
        DeckFile.ImportResult r = DeckFile.addAsNew(friend, deck, deck.subjectName());
        assertEquals(2, r.topics());
        assertEquals(3, r.cards());
        Flashcard c = friend.getTopics(r.subject()).get(0).getCards().get(0);
        assertEquals("Ratio test?", c.getQuestion());
        assertTrue(c.isNew());
        assertTrue(c.getHistory().isEmpty());
    }

    @Test
    void backupExportKeepsProgress() throws Exception {
        DeckFile.Deck deck = roundTrip(true);
        StudyLibrary other = new StudyLibrary();
        Subject s = DeckFile.addAsNew(other, deck, "Analysis 2").subject();
        Flashcard c = other.getTopics(s).get(0).getCards().get(0);
        assertEquals(15, c.getIntervalDays());
        assertEquals(day.plusDays(15), c.getDueDate());
        assertEquals(learned.getHistory(), c.getHistory());
    }

    @Test
    void cardsOnlyDeckCarriesNoDates() throws Exception {
        for (DeckFile.DeckTopic t : roundTrip(false).topics()) {
            for (DeckFile.DeckCard c : t.cards()) assertNull(c.due());
        }
    }

    @Test
    void importingTwiceCreatesDistinctItems() throws Exception {
        DeckFile.Deck deck = roundTrip(false);
        StudyLibrary friend = new StudyLibrary();
        Subject first = DeckFile.addAsNew(friend, deck, DeckFile.freeName(friend, deck.subjectName())).subject();
        Subject second = DeckFile.addAsNew(friend, deck, DeckFile.freeName(friend, deck.subjectName())).subject();
        assertEquals("Analysis 2 (2)", second.getName());
        assertFalse(first.equals(second));
        assertFalse(friend.getCards(first).get(0).equals(friend.getCards(second).get(0)));
        assertEquals(6, friend.getAllCards().size());
    }

    @Test
    void freeNameSkipsTakenNumbers() {
        lib.addSubject("Analysis 2 (2)");
        assertEquals("Analysis 2 (3)", DeckFile.freeName(lib, "Analysis 2"));
        assertEquals("analysis 2 (3)", DeckFile.freeName(lib, "analysis 2"), "names clash ignoring case");
        assertEquals("Physics", DeckFile.freeName(lib, "Physics"));
    }

    @Test
    void mergeAddsOnlyWhatIsMissing() throws Exception {
        DeckFile.Deck deck = roundTrip(false);
        StudyLibrary mine = new StudyLibrary();
        Subject s = mine.addSubject("Analysis 2");
        Topic series = mine.addTopic(s, "power series"); // same topic, different case
        mine.addCard(series, "  ratio   TEST? ", "my own answer"); // same question, different spacing

        DeckFile.ImportResult r = DeckFile.mergeInto(mine, deck, s);
        assertEquals(1, r.topics(), "only Integrals is new");
        assertEquals(2, r.cards(), "Root test and the integral card");
        assertEquals("my own answer", series.getCards().get(0).getAnswer());

        assertEquals(0, DeckFile.mergeInto(mine, deck, s).cards(), "merging again adds nothing");
    }

    @Test
    void aLibraryFileIsNotADeck() throws Exception {
        new LibraryRepository(file).save(lib);
        CorruptFileException e = assertThrows(CorruptFileException.class, () -> DeckFile.read(file));
        assertTrue(e.getMessage().contains("not a Sturge deck"), e.getMessage());
    }

    @Test
    void foreignClassesAreRefusedByTheFilter() throws Exception {
        // A serialized object of a class outside the allow-list, behind a valid header.
        try (var out = new java.io.ObjectOutputStream(Files.newOutputStream(file))) {
            out.writeUTF(DeckFile.TAG);
            out.writeInt(DeckFile.VERSION);
            out.writeObject(new javax.swing.text.SimpleAttributeSet());
        }
        CorruptFileException e = assertThrows(CorruptFileException.class, () -> DeckFile.read(file));
        assertTrue(e.getMessage().contains("does not accept"), e.getMessage());
    }
}
