package hu.bme.sturge.controller;

import javax.swing.Timer;

/**
 * Saves shortly after the last change rather than after every single one.
 *
 * <p>Typing a sentence in the topic notes is 40 changes in a few seconds; answering cards is
 * one change every few seconds. Saving the whole library 40 times would be wasteful, so each
 * change only <em>asks</em> for a save, restarting a short timer. The save happens once the
 * changes pause for {@link #DELAY_MS}. This technique is called <b>debouncing</b>.
 *
 * <p>{@code javax.swing.Timer} (not {@code java.util.Timer}) runs its action on the Swing event
 * thread, the same thread that changes the library, so a save never sees a half-made change.
 */
public final class AutoSaver {

    static final int DELAY_MS = 600;

    private final Timer timer;
    private final Runnable save;

    public AutoSaver(Runnable save) {
        this.save = save;
        this.timer = new Timer(DELAY_MS, e -> save.run());
        timer.setRepeats(false);
    }

    /** Something changed: save soon, unless something else changes first. */
    public void requestSave() {
        timer.restart();
    }

    /** Save now if a save is pending. Called when the app closes, so nothing is lost. */
    public void flush() {
        if (timer.isRunning()) {
            timer.stop();
            save.run();
        }
    }
}
