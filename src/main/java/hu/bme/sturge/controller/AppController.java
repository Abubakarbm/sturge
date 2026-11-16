package hu.bme.sturge.controller;

import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.view.MainFrame;
import hu.bme.sturge.view.Screen;

import java.time.LocalDate;

/**
 * Receives every user action from the view, changes the model, and tells the view
 * to refresh. The view never edits the model directly; the model never knows Swing exists.
 *
 * <p>Actions marked "phase n" are wired into the menu now so the menu bar is complete,
 * and get their real body in that build phase.
 */
public class AppController {

    private final StudyLibrary library;
    private MainFrame frame;

    public AppController(StudyLibrary library) {
        this.library = library;
    }

    /** Two-step wiring: the frame needs the controller to build its menus, and vice versa. */
    public void attach(MainFrame frame) {
        this.frame = frame;
        frame.refresh();
        frame.show(Screen.TODAY);
    }

    public StudyLibrary getLibrary() {
        return library;
    }

    /** One place to ask for "today", so tests and the demo can pin the date later. */
    public LocalDate today() {
        return LocalDate.now();
    }

    // ------------------------------------------------------------ navigation

    public void navigate(Screen screen) {
        frame.show(screen);
    }

    // ------------------------------------------------------------- library

    public void newSubject() { notYet("New subject", 2); }
    public void newTopic() { notYet("New topic", 2); }
    public void newFlashcard() { notYet("New flashcard", 2); }
    public void renameSelected() { notYet("Rename", 2); }
    public void deleteSelected() { notYet("Delete", 2); }

    // --------------------------------------------------------------- study

    public void startSession() { notYet("Study sessions", 4); }
    public void openSettings() { notYet("Settings", 4); }

    // ---------------------------------------------------------------- file

    public void save() { notYet("Saving", 7); }
    public void importDeck() { notYet("Import", 7); }
    public void exportDeck() { notYet("Export", 7); }

    public void quit() {
        // Phase 7: save before exiting.
        frame.dispose();
        System.exit(0);
    }

    // ---------------------------------------------------------------- help

    public void showShortcuts() { frame.showShortcuts(); }
    public void showAbout() { frame.showAbout(); }

    private void notYet(String what, int phase) {
        frame.flash(what + " arrives in phase " + phase + ".");
    }
}
