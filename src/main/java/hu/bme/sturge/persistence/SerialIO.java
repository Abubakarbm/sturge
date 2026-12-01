package hu.bme.sturge.persistence;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.StreamCorruptedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The two careful steps every Sturge file goes through. Both the library and exported
 * decks use them, so the care is written once.
 *
 * <p>File layout:
 * <pre>
 *   "STURGE-LIBRARY"   (a short text tag: what kind of file this is)
 *   1                  (format version)
 *   [the object]       (Java serialization of the whole object graph)
 * </pre>
 * The tag lets Sturge reject a random file with a clear message before trying to
 * deserialize it, and the version lets a future Sturge recognise an old file.
 */
final class SerialIO {

    /**
     * Only Sturge's own classes and the JDK may be deserialized, at most 64 objects deep.
     *
     * <p>Why: {@code readObject} creates whatever classes the file names. A crafted file (for
     * example a deck "shared by a classmate") could name a dangerous class on the classpath.
     * An allow-list filter, built into Java since version 9, refuses anything else before it
     * is created.
     */
    static final ObjectInputFilter FILTER =
            ObjectInputFilter.Config.createFilter("maxdepth=64;hu.bme.sturge.**;java.**;!*");

    private SerialIO() {
    }

    /**
     * Writes to a temporary file in the same folder, then moves it over the real file.
     * A move within one folder is atomic: anyone reading sees either the complete old file
     * or the complete new one. If the app crashes or the disk fills up halfway through,
     * the previous save is untouched.
     */
    static void writeAtomically(Path file, String tag, int version, Object payload) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path tmp = Files.createTempFile(dir, file.getFileName().toString(), ".tmp");
        try {
            try (OutputStream raw = Files.newOutputStream(tmp);
                 ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(raw))) {
                out.writeUTF(tag);
                out.writeInt(version);
                out.writeObject(payload);
            }
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); // some file systems can't
            }
        } finally {
            Files.deleteIfExists(tmp); // only still there if something failed
        }
    }

    /** Reads a file written by {@link #writeAtomically}, checking tag, version and type. */
    static <T> T read(Path file, String tag, int version, Class<T> type) throws IOException, CorruptFileException {
        try (InputStream raw = Files.newInputStream(file);
             ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(raw))) {
            in.setObjectInputFilter(FILTER);
            String found = in.readUTF();
            if (!tag.equals(found)) {
                throw new CorruptFileException("This is not a Sturge " + describe(tag) + " file.");
            }
            int v = in.readInt();
            if (v > version) {
                throw new CorruptFileException("This file was saved by a newer version of Sturge.");
            }
            Object o = in.readObject();
            if (!type.isInstance(o)) throw new CorruptFileException("The file does not contain a " + describe(tag) + ".");
            return type.cast(o);
        } catch (StreamCorruptedException | java.io.EOFException | java.io.UTFDataFormatException e) {
            throw new CorruptFileException("The file is damaged or not a Sturge file.", e);
        } catch (InvalidClassException e) {
            throw new CorruptFileException("The file contains data Sturge does not accept.", e);
        } catch (ClassNotFoundException e) {
            throw new CorruptFileException("The file refers to data this version of Sturge does not know.", e);
        }
    }

    private static String describe(String tag) {
        return tag.endsWith("DECK") ? "deck" : "library";
    }
}
