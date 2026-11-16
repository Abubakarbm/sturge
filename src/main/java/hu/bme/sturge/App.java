package hu.bme.sturge;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.view.MainFrame;
import hu.bme.sturge.view.Theme;

import javax.swing.SwingUtilities;
import java.util.Arrays;

/**
 * Entry point. Wires model, controller and view, then shows the window.
 *
 * <p>Run with {@code --demo} to open with a sample library instead of an empty one.
 * Phase 7 replaces the empty library with the one loaded from {@code ~/.sturge/library.sfg}.
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        boolean demo = Arrays.asList(args).contains("--demo");
        Theme.install();

        // All Swing work happens on the Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> {
            StudyLibrary library = demo ? SampleData.create() : new StudyLibrary();
            AppController controller = new AppController(library);
            MainFrame frame = new MainFrame(controller);
            controller.attach(frame);
            frame.setVisible(true);
        });
    }
}
