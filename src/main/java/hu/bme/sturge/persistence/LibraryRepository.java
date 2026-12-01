package hu.bme.sturge.persistence;

import hu.bme.sturge.model.StudyLibrary;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Saves and loads the student's whole library: use case UC12.
 *
 * <p>Because {@link StudyLibrary} and everything inside it is {@code Serializable}, saving is
 * a single {@code writeObject(library)}: Java follows every reference (subjects, topics, cards,
 * review history, deadlines, sessions, settings) and writes the whole graph.
 *
 * <p>The file is {@code ~/.sturge/library.sfg} by default. Tests pass a file in a
 * temporary folder instead, so they never touch the real library.
 */
public class LibraryRepository {

    static final String TAG = "STURGE-LIBRARY";
    static final int VERSION = 1;

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path file;

    public LibraryRepository(Path file) {
        this.file = file;
    }

    /** {@code ~/.sturge/library.sfg}: a hidden folder in the user's home, as most desktop apps use. */
    public static Path defaultFile() {
        return Path.of(System.getProperty("user.home"), ".sturge", "library.sfg");
    }

    public Path getFile() {
        return file;
    }

    /**
     * The saved library, or empty if there is no save file yet (the first run).
     *
     * @throws CorruptFileException if a file exists but cannot be read
     */
    public Optional<StudyLibrary> load() throws CorruptFileException {
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(SerialIO.read(file, TAG, VERSION, StudyLibrary.class));
        } catch (IOException e) {
            throw new CorruptFileException("The library file could not be read: " + e.getMessage(), e);
        }
    }

    /** Writes the library atomically (see {@link SerialIO#writeAtomically}). */
    public void save(StudyLibrary library) throws IOException {
        SerialIO.writeAtomically(file, TAG, VERSION, library);
    }

    /**
     * Moves an unreadable file aside as {@code library.sfg.broken-20261201-143000}, so the app
     * can start with an empty library without destroying data that might still be rescued.
     *
     * @return where the file was moved
     */
    public Path quarantine() throws IOException {
        Path target = file.resolveSibling(file.getFileName() + ".broken-" + LocalDateTime.now().format(STAMP));
        return Files.move(file, target);
    }
}
