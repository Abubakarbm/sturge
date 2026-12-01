package hu.bme.sturge.persistence;

/**
 * A file exists but can't be read as a Sturge file: damaged, truncated, from a newer
 * version, or not a Sturge file at all. The message is written for the student.
 *
 * <p>A checked exception on purpose: every caller must decide what to do with a bad
 * file (start empty and keep a backup, or show an error), so the compiler makes sure
 * none of them forgets.
 */
public class CorruptFileException extends Exception {

    public CorruptFileException(String message, Throwable cause) {
        super(message, cause);
    }

    public CorruptFileException(String message) {
        super(message);
    }
}
