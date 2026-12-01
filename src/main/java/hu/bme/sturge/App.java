package hu.bme.sturge;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.persistence.CorruptFileException;
import hu.bme.sturge.persistence.LibraryRepository;
import hu.bme.sturge.view.MainFrame;
import hu.bme.sturge.view.Theme;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Entry point. Loads the library, wires model, controller and view, then shows the window.
 *
 * <p>Normally the library is read from {@code ~/.sturge/library.sfg} and saved back there
 * automatically. Run with {@code --demo} to open a sample library that is never saved, so
 * the demo can't overwrite real data.
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        boolean demo = Arrays.asList(args).contains("--demo");
        Theme.install();

        // All Swing work happens on the Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> {
            AppController controller;
            String problem = null;
            if (demo) {
                controller = new AppController(SampleData.create());
            } else {
                LibraryRepository repository = new LibraryRepository(LibraryRepository.defaultFile());
                StudyLibrary library;
                try {
                    library = repository.load().orElseGet(StudyLibrary::new);
                } catch (CorruptFileException e) {
                    library = new StudyLibrary();
                    problem = e.getMessage() + " " + rescue(repository);
                }
                controller = new AppController(library, repository);
            }
            MainFrame frame = new MainFrame(controller);
            controller.attach(frame);
            frame.setVisible(true);
            if (problem != null) controller.reportStartupProblem(problem);
        });
    }

    /**
     * Moves the unreadable file aside, so the next save can't overwrite it.
     *
     * @return a sentence for the student saying what happened to it
     */
    private static String rescue(LibraryRepository repository) {
        try {
            Path kept = repository.quarantine();
            return "Sturge started with an empty library. The old file was kept as "
                    + kept.getFileName() + " in the same folder.";
        } catch (IOException e) {
            return "Sturge started with an empty library, but could not move the old file aside ("
                    + e.getMessage() + "). Copy it somewhere safe before making changes.";
        }
    }
}
