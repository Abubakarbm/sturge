package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.SchedulerType;
import hu.bme.sturge.model.StudyItem;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.scheduler.ReviewSession;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.ButtonGroup;
import javax.swing.JMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/**
 * The application window: menu bar on top, sidebar on the left, the current
 * screen in the middle (a {@link CardLayout}), and a status line at the bottom.
 */
public class MainFrame extends JFrame {

    /** Ctrl on Windows and Linux, Cmd on macOS. */
    private static final int MOD = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

    private final AppController controller;
    private final Sidebar sidebar;
    private final StatusBar status = new StatusBar();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final TodayView today;
    private final LibraryView library;
    private final HistoryView history;
    private final DeadlinesView deadlines;
    private final DashboardView dashboard;
    private final StudyView study;
    private final Map<SchedulerType, JRadioButtonMenuItem> schedulerItems = new EnumMap<>(SchedulerType.class);

    /** The study screen is a card in the same CardLayout, but not a sidebar entry. */
    private static final String STUDY = "STUDY";
    private final Map<Screen, Page> pages = new EnumMap<>(Screen.class);

    public MainFrame(AppController controller) {
        super("Sturge");
        this.controller = controller;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { controller.quit(); }
        });
        setMinimumSize(new Dimension(920, 600));
        setSize(1200, 780);
        setLocationRelativeTo(null);

        setJMenuBar(buildMenuBar());

        sidebar = new Sidebar(controller);
        today = new TodayView(controller);
        pages.put(Screen.TODAY, today);
        library = new LibraryView(controller);
        pages.put(Screen.LIBRARY, library);
        deadlines = new DeadlinesView(controller);
        pages.put(Screen.DEADLINES, deadlines);
        history = new HistoryView(controller);
        pages.put(Screen.HISTORY, history);
        dashboard = new DashboardView(controller);
        pages.put(Screen.DASHBOARD, dashboard);
        pages.forEach((s, p) -> content.add(p, s.name()));
        study = new StudyView(controller);
        content.add(study, STUDY);
        content.setBackground(Theme.PAPER);

        JPanel main = new JPanel(new BorderLayout());
        main.add(content, BorderLayout.CENTER);
        main.add(status, BorderLayout.SOUTH);

        getContentPane().setBackground(Theme.PAPER);
        getContentPane().add(sidebar, BorderLayout.WEST);
        getContentPane().add(main, BorderLayout.CENTER);
    }

    // ------------------------------------------------------------ menu bar

    private JMenuBar buildMenuBar() {
        JMenuBar bar = new JMenuBar();

        JMenu file = menu("File");
        file.add(item("Import deck…", 0, 0, controller::importDeck));
        file.add(item("Export deck…", 0, 0, controller::exportDeck));
        file.addSeparator();
        file.add(item("Save", KeyEvent.VK_S, MOD, controller::save));
        file.addSeparator();
        file.add(item("Quit", KeyEvent.VK_Q, MOD, controller::quit));

        JMenu subject = menu("Subject");
        subject.add(item("New subject", KeyEvent.VK_N, MOD, controller::newSubject));
        subject.add(item("New topic", KeyEvent.VK_T, MOD, controller::newTopic));
        subject.add(item("New flashcard", KeyEvent.VK_N, MOD | InputEvent.SHIFT_DOWN_MASK, controller::newFlashcard));
        subject.add(item("New deadline\u2026", KeyEvent.VK_D, MOD, controller::newDeadline));
        subject.addSeparator();
        subject.add(item("Rename…", KeyEvent.VK_F2, 0, controller::renameSelected));
        subject.add(item("Delete…", KeyEvent.VK_DELETE, 0, controller::deleteSelected));

        JMenu study = menu("Study");
        study.add(item("Start review", KeyEvent.VK_ENTER, MOD, controller::startSession));
        study.addSeparator();
        study.add(schedulerMenu());
        study.add(item("Settings…", KeyEvent.VK_COMMA, MOD, controller::openSettings));

        JMenu reports = menu("Reports");
        int key = KeyEvent.VK_1;
        for (Screen s : Screen.values()) {
            reports.add(item(s.title(), key++, MOD, () -> controller.navigate(s)));
        }

        JMenu help = menu("Help");
        help.add(item("Keyboard shortcuts", KeyEvent.VK_SLASH, MOD, controller::showShortcuts));
        help.add(item("About Sturge", 0, 0, controller::showAbout));

        bar.add(file);
        bar.add(subject);
        bar.add(study);
        bar.add(reports);
        bar.add(help);
        return bar;
    }

    /**
     * No mnemonics on purpose: Metal underlines them permanently, which is visual noise.
     * Every command has an accelerator instead, and F10 still opens the menu bar.
     */
    /**
     * One radio item per algorithm. A {@link ButtonGroup} makes them mutually exclusive:
     * selecting one deselects the others, so the menu always shows exactly one choice.
     * Looping over {@code SchedulerType.values()} means a new algorithm appears here
     * without touching this method.
     */
    private JMenu schedulerMenu() {
        JMenu m = new JMenu("Scheduler");
        ButtonGroup group = new ButtonGroup();
        for (SchedulerType type : SchedulerType.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(type.toString());
            schedulerItems.put(type, item);
            item.setSelected(type == controller.getLibrary().getSchedulerType());
            item.addActionListener(e -> controller.setSchedulerType(type));
            group.add(item);
            m.add(item);
        }
        return m;
    }

    private static JMenu menu(String name) {
        return new JMenu(name);
    }

    /** Builds a menu item from an {@link Action}, so the same action can later back a button too. */
    private static JMenuItem item(String name, int key, int modifiers, Runnable run) {
        Action a = new AbstractAction(name) {
            @Override public void actionPerformed(ActionEvent e) { run.run(); }
        };
        if (key != 0) a.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(key, modifiers));
        return new JMenuItem(a);
    }

    // ------------------------------------------------------- called by controller

    /** Opens the study screen on a new session. No sidebar entry is highlighted meanwhile. */
    public void showStudy(ReviewSession session) {
        study.start(session);
        cards.show(content, STUDY);
        sidebar.select(null);
        sidebar.selectInTree(null);
    }

    public void showSummary(StudySession record) {
        study.showSummary(record);
    }

    /** Cheap refresh during a session: only the sidebar's counts, not every screen. */
    public void refreshCounts() {
        sidebar.refresh(controller.today());
    }

    public void show(Screen screen) {
        cards.show(content, screen.name());
        sidebar.select(screen);
        if (screen != Screen.LIBRARY) sidebar.selectInTree(null);
    }

    /** Switches to the Library screen showing {@code item} and highlights it in the tree. */
    public void showInLibrary(StudyItem item) {
        library.show(item);
        show(Screen.LIBRARY);
        sidebar.selectInTree(item);
    }

    public void expandSubjects() {
        sidebar.expandSubjects();
    }

    /** Re-reads the model into every visible part of the window. */
    public void refresh() {
        LocalDate day = controller.today();
        StudyLibrary lib = controller.getLibrary();
        sidebar.refresh(day);
        today.refresh();
        library.refresh();
        history.refresh();
        deadlines.refresh();
        dashboard.refresh();
        // The algorithm can also change from Settings, so the radio items follow the model.
        schedulerItems.get(lib.getSchedulerType()).setSelected(true);
        int subjects = lib.getSubjects().size();
        int cardsTotal = lib.getAllCards().size();
        String summary = subjects == 0 ? "Empty library"
                : subjects + (subjects == 1 ? " subject" : " subjects") + "  ·  " + cardsTotal + " cards  ·  " + controller.getScheduler().name();
        status.setSummary(controller.isSaving() ? summary : summary + "  ·  demo, not saved");
    }

    public void flash(String message) {
        status.flash(message);
    }

    /** A styled list of shortcuts instead of the grey system message box. */
    public void showShortcuts() {
        String mod = MOD == InputEvent.META_DOWN_MASK ? "\u2318" : "Ctrl+";
        FormDialog d = new FormDialog(this, "Keyboard shortcuts", "Close");
        d.addRows(
                mod + "Enter", "Start review",
                mod + "N", "New subject",
                mod + "T", "New topic",
                mod + "Shift+N", "New flashcard",
                mod + "1 \u2013 5", "Switch screen",
                mod + "S", "Save now (Sturge also saves by itself)",
                "Space", "Reveal the answer",
                "1 \u2013 4", "Rate: Again, Hard, Good, Easy",
                "Esc", "End the session (answers so far are kept)");
        d.hideCancel();
        d.open(() -> null);
    }

    public void showAbout() {
        FormDialog d = new FormDialog(this, "Sturge 1.0", "Close");
        d.addMessage("A study planner with spaced repetition. It schedules your flashcards with "
                + "SM-2 or Leitner boxes and spreads your preparation around your deadlines.");
        d.addRows("Library", controller.dataLocation(),
                "Made for", "BME Java homework, 2026");
        d.hideCancel();
        d.open(() -> null);
    }

    /**
     * Asks for a deck file to open ({@code save} false) or to write ({@code save} true).
     * The chooser remembers its folder between calls.
     *
     * @return the chosen file, or null if the user cancelled
     */
    public Path chooseDeckFile(boolean save, String suggestedName) {
        JFileChooser chooser = new JFileChooser(lastDeckFolder);
        chooser.setDialogTitle(save ? "Export deck" : "Import deck");
        chooser.setFileFilter(new FileNameExtensionFilter("Sturge decks (*.sdeck)", "sdeck"));
        if (suggestedName != null) chooser.setSelectedFile(new File(lastDeckFolder, suggestedName));
        int answer = save ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (answer != JFileChooser.APPROVE_OPTION) return null;
        lastDeckFolder = chooser.getCurrentDirectory();
        return chooser.getSelectedFile().toPath();
    }

    private File lastDeckFolder = new File(System.getProperty("user.home"));
}
