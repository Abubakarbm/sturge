package hu.bme.sturge.controller;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudyItem;
import hu.bme.sturge.model.SchedulerType;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import hu.bme.sturge.persistence.CorruptFileException;
import hu.bme.sturge.persistence.DeckFile;
import hu.bme.sturge.persistence.LibraryRepository;
import hu.bme.sturge.scheduler.Conflict;
import hu.bme.sturge.scheduler.DeadlineAnalyzer;
import hu.bme.sturge.scheduler.ReviewQueue;
import hu.bme.sturge.scheduler.ReviewSession;
import hu.bme.sturge.scheduler.Scheduler;
import hu.bme.sturge.view.FlatButton;
import hu.bme.sturge.view.FormDialog;
import hu.bme.sturge.view.LibraryTreeModel;
import hu.bme.sturge.view.MainFrame;
import hu.bme.sturge.view.Screen;
import hu.bme.sturge.view.TopicPicker;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Receives every user action from the view, changes the model, and tells the view
 * to refresh. The view never edits the model directly; the model never knows Swing exists.
 *
 * <p>Every editing action follows the same four steps:
 * <ol>
 *   <li>ask the user (a {@link FormDialog});</li>
 *   <li>change the model ({@link StudyLibrary} enforces the rules and throws if one is broken);</li>
 *   <li>tell the tree what changed ({@link LibraryTreeModel} fires an event);</li>
 *   <li>refresh the rest of the window and select the result.</li>
 * </ol>
 */
public class AppController {

    private final StudyLibrary library;
    private final LibraryTreeModel treeModel;
    private MainFrame frame;

    /** The active algorithm. Always matches {@code library.getSchedulerType()}. */
    private Scheduler scheduler;

    /** What the student is looking at in the library: a subject, topic, card, or nothing. */
    private StudyItem selection;

    /** Where the library is saved; {@code null} in demo mode, where nothing is saved. */
    private final LibraryRepository repository;
    private final AutoSaver autoSaver;

    /** A controller whose library is kept in memory only (demo mode, and tests). */
    public AppController(StudyLibrary library) {
        this(library, null);
    }

    public AppController(StudyLibrary library, LibraryRepository repository) {
        this.library = library;
        this.repository = repository;
        this.treeModel = new LibraryTreeModel(library);
        this.scheduler = Scheduler.of(library.getSchedulerType());
        this.autoSaver = new AutoSaver(this::saveQuietly);
    }

    /** For the About dialog: where the library lives, or that it isn't saved. */
    public String dataLocation() {
        return repository == null ? "Demo mode, not saved" : display(repository.getFile());
    }

    /** False in demo mode: the status line says so, and nothing is written to disk. */
    public boolean isSaving() {
        return repository != null;
    }

    /** Two-step wiring: the frame needs the controller to build its menus, and vice versa. */
    public void attach(MainFrame frame) {
        this.frame = frame;
        frame.refresh();
        frame.show(Screen.TODAY);
        // UC7 also runs at start-up: a quiet note, not a dialog, so opening the app is never blocked.
        int n = conflicts().size();
        if (n > 0) frame.flash(n + (n == 1 ? " workload warning" : " workload warnings") + ". See Deadlines.");
    }

    public StudyLibrary getLibrary() {
        return library;
    }

    public LibraryTreeModel getTreeModel() {
        return treeModel;
    }

    /** One place to ask for "today", so tests and the demo can pin the date later. */
    public LocalDate today() {
        return LocalDate.now();
    }

    // ------------------------------------------------------------ navigation

    public void navigate(Screen screen) {
        leaveSession();
        if (screen == Screen.LIBRARY) {
            select(null); // the Library entry always opens the overview
        } else {
            selection = null;
            frame.show(screen);
        }
    }

    /** Shows {@code item} on the Library screen and highlights it in the tree. */
    public void select(StudyItem item) {
        leaveSession();
        selection = item;
        frame.showInLibrary(item);
    }

    public StudyItem getSelection() {
        return selection;
    }

    // ------------------------------------------------------------- subjects

    public void newSubject() {
        FormDialog d = new FormDialog(frame, "New subject", "Create");
        JTextField name = d.addField("Name", "");
        JTextField code = d.addField("Course code (optional)", "");
        Subject[] created = new Subject[1];
        if (d.open(attempt(() -> {
            created[0] = library.addSubject(name.getText());
            created[0].setCode(code.getText());
        })) == 0) return;

        treeModel.fireInserted(library, created[0]);
        changed("Created " + created[0].getName());
        select(created[0]);
    }

    // --------------------------------------------------------------- topics

    /** Menu and shortcut version: adds to the subject that is selected, or that owns the selection. */
    public void newTopic() {
        Subject target = subjectOfSelection();
        if (target == null) {
            frame.flash(library.getSubjects().isEmpty() ? "Create a subject first." : "Select a subject first.");
            return;
        }
        newTopic(target);
    }

    public void newTopic(Subject subject) {
        FormDialog d = new FormDialog(frame, "New topic in " + subject.getName(), "Create");
        JTextField name = d.addField("Name", "");
        Topic[] created = new Topic[1];
        if (d.open(attempt(() -> created[0] = library.addTopic(subject, name.getText()))) == 0) return;

        treeModel.fireInserted(subject, created[0]);
        changed("Created " + created[0].getName());
        select(created[0]);
    }

    public void moveTopic(Topic topic, Subject to) {
        Subject from = library.subjectOf(topic).orElseThrow();
        library.moveTopic(topic, from, to);
        // Moving changes two branches at once; rebuilding is simpler than two events.
        treeModel.fireStructureChanged();
        frame.expandSubjects();
        changed("Moved " + topic.getName() + " to " + to.getName());
        select(topic);
    }

    public void updateNotes(Topic topic, String notes) {
        topic.setNotes(notes);
        // No refresh: the notes editor is the only view of the notes, and rebuilding the
        // page while the user types would throw away the caret. Saving is debounced, so a
        // sentence typed quickly is saved once, when the typing pauses.
        autoSaver.requestSave();
    }

    // ---------------------------------------------------------------- cards

    public void newFlashcard() {
        Topic target = topicOfSelection();
        if (target == null) {
            frame.flash("Select a topic first.");
            return;
        }
        newFlashcard(target);
    }

    /** The dialog stays open after each card, so a whole lecture can be entered in one go. */
    public void newFlashcard(Topic topic) {
        FormDialog d = new FormDialog(frame, "New card in " + topic.getName(), "Add card");
        JTextArea question = d.addArea("Question", "", 3);
        JTextArea answer = d.addArea("Answer", "", 4);
        d.repeatAfterSubmit("Done");
        int added = d.open(attempt(() -> {
            Flashcard c = library.addCard(topic, question.getText(), answer.getText());
            treeModel.fireInserted(topic, c);
        }));
        if (added == 0) return;
        changed(added == 1 ? "Added 1 card" : "Added " + added + " cards");
        select(topic);
    }

    public void resetProgress(Flashcard card) {
        if (!confirm("Reset this card?", "It becomes new and due today. Its review history is deleted.", "Reset")) {
            return;
        }
        card.resetProgress();
        changed("Progress reset");
        select(card);
    }

    // ------------------------------------------------------- rename / delete

    public void renameSelected() {
        if (selection == null) frame.flash("Select something in the library first.");
        else if (selection instanceof Deadline d) editDeadline(d);
        else rename(selection);
    }

    /** "Rename" means the obvious edit for each kind of item. */
    public void rename(StudyItem item) {
        if (item instanceof Subject s) editSubject(s);
        else if (item instanceof Topic t) renameTopic(t);
        else if (item instanceof Flashcard c) editCard(c);
    }

    private void editSubject(Subject s) {
        FormDialog d = new FormDialog(frame, "Edit subject", "Save");
        JTextField name = d.addField("Name", s.getName());
        JTextField code = d.addField("Course code (optional)", s.getCode());
        if (d.open(attempt(() -> {
            library.renameSubject(s, name.getText());
            s.setCode(code.getText());
        })) == 0) return;
        treeModel.fireChanged(s);
        changed("Saved");
        select(s);
    }

    private void renameTopic(Topic t) {
        FormDialog d = new FormDialog(frame, "Rename topic", "Save");
        JTextField name = d.addField("Name", t.getName());
        if (d.open(attempt(() -> library.renameTopic(t, name.getText()))) == 0) return;
        treeModel.fireChanged(t);
        changed("Saved");
        select(t);
    }

    private void editCard(Flashcard c) {
        FormDialog d = new FormDialog(frame, "Edit card", "Save");
        JTextArea question = d.addArea("Question", c.getQuestion(), 3);
        JTextArea answer = d.addArea("Answer", c.getAnswer(), 4);
        // Validate both before changing either, so a bad answer cannot leave a half-edited card.
        if (d.open(attempt(() -> {
            if (answer.getText().isBlank()) throw new IllegalArgumentException("Answer must not be empty");
            c.setQuestion(question.getText());
            c.setAnswer(answer.getText());
        })) == 0) return;
        treeModel.fireChanged(c);
        changed("Saved");
        select(c);
    }

    public void deleteSelected() {
        if (selection == null) frame.flash("Select something in the library first.");
        else delete(selection);
    }

    public void delete(StudyItem item) {
        if (item instanceof Subject s) {
            int topics = library.getTopics(s).size(), cards = library.getCards(s).size();
            if (!confirm("Delete " + s.getName() + "?",
                    "Its " + plural(topics, "topic") + " and " + plural(cards, "card")
                            + " are deleted with it. This cannot be undone.", "Delete")) return;
            treeModel.removeAndFire(library, s, () -> library.removeSubject(s));
            changed("Deleted " + s.getName());
            select(null);
        } else if (item instanceof Topic t) {
            Subject parent = library.subjectOf(t).orElseThrow();
            if (!confirm("Delete " + t.getName() + "?",
                    "Its notes and " + plural(t.getCards().size(), "card")
                            + " are deleted with it. This cannot be undone.", "Delete")) return;
            treeModel.removeAndFire(parent, t, () -> library.removeTopic(parent, t));
            changed("Deleted " + t.getName());
            select(parent);
        } else if (item instanceof Flashcard c) {
            Topic parent = library.topicOf(c).orElseThrow();
            if (!confirm("Delete this card?", "Its review history is deleted with it.", "Delete")) return;
            treeModel.removeAndFire(parent, c, () -> library.removeCard(c));
            changed("Card deleted");
            select(parent);
        } else if (item instanceof Deadline d) {
            if (!confirm("Delete " + d.getName() + "?", "This cannot be undone.", "Delete")) return;
            library.removeDeadline(d);
            selection = null;
            changed("Deleted " + d.getName());
        }
    }

    // ------------------------------------------------------------ deadlines

    /** The type choices for the deadline dialog, in the order they appear. */
    private static final DeadlineType[] TYPES = DeadlineType.values();

    /** UC6: a new deadline, due in a week unless the student says otherwise. */
    public void newDeadline() {
        Deadline[] created = new Deadline[1];
        if (!deadlineDialog("New deadline", "Create", null, (title, type, due, hours, topics) -> {
            if (due.isBefore(today())) throw new IllegalArgumentException("The due date is in the past");
            Deadline d = new Deadline(title, type, due, hours);
            d.coverOnly(topics);
            library.addDeadline(d);
            created[0] = d;
        })) return;
        changed("Added " + created[0].getName());
        frame.show(Screen.DEADLINES);
        warnAbout(created[0]);
    }

    /** UC6: change an existing deadline. Moving it goes through the library so the calendar stays sorted. */
    public void editDeadline(Deadline d) {
        LocalDate before = d.getDueDate();
        if (!deadlineDialog("Edit deadline", "Save", d, (title, type, due, hours, topics) -> {
            // A deadline already past may keep its date; only moving it into the past is refused.
            if (!due.equals(before) && due.isBefore(today())) {
                throw new IllegalArgumentException("The due date is in the past");
            }
            Deadline probe = new Deadline(title, type, due, hours); // validates every field first,
            d.setName(probe.getName());                               // so a bad value changes nothing
            d.setType(type);
            d.setEffortHours(hours);
            d.coverOnly(topics);
            if (!due.equals(before)) library.rescheduleDeadline(d, due);
        })) return;
        changed("Saved " + d.getName());
        warnAbout(d);
    }

    /** What the deadline dialog hands back once its fields have been parsed. */
    @FunctionalInterface
    private interface DeadlineChange {
        void apply(String title, DeadlineType type, LocalDate due, double hours, List<Topic> topics);
    }

    /**
     * The shared dialog for new and edit. Typed text is parsed by {@link DateInput}; any rule
     * broken (here or in the model) becomes a message under the fields, and the dialog stays open.
     *
     * @return true if the change was applied
     */
    private boolean deadlineDialog(String heading, String action, Deadline existing, DeadlineChange change) {
        FormDialog dlg = new FormDialog(frame, heading, action);
        JTextField title = dlg.addField("Title", existing == null ? "" : existing.getName());
        JComboBox<DeadlineType> type = dlg.addCombo("Type",
                existing == null ? DeadlineType.HOMEWORK : existing.getType(), TYPES);
        JTextField due = dlg.addField("Due date (YYYY-MM-DD)",
                (existing == null ? today().plusDays(7) : existing.getDueDate()).toString());
        JTextField hours = dlg.addField("Estimated effort (hours)",
                existing == null ? "3" : trimHours(existing.getEffortHours()));
        TopicPicker topics = dlg.addTopicPicker("Topics it covers (click to tick)",
                new TopicPicker(library, existing == null ? Set.of() : existing.getTopicIds()));
        return dlg.open(attempt(() -> change.apply(title.getText(), (DeadlineType) type.getSelectedItem(),
                DateInput.parseDate(due.getText()), DateInput.parseHours(hours.getText()),
                topics.chosenTopics()))) > 0;
    }

    /** UC7 after a change: if the deadline is now part of a conflict, say so once, in a dialog. */
    private void warnAbout(Deadline d) {
        List<Conflict> mine = conflicts().stream().filter(c -> c.involves(d)).toList();
        if (mine.isEmpty()) return;
        FormDialog w = new FormDialog(frame, mine.size() == 1 ? "Workload warning" : mine.size() + " workload warnings", "OK");
        for (Conflict c : mine) w.addMessage(c.describe(library.getDailyLimitHours()));
        w.hideCancel();
        w.open(() -> null);
    }

    /** Ticking the box in the table. Cheap to undo, so no confirmation. */
    public void toggleCompleted(Deadline d) {
        d.setCompleted(!d.isCompleted());
        changed(d.isCompleted() ? "Marked " + d.getName() + " as done" : "Reopened " + d.getName());
    }

    /** A row selected in the Deadlines table becomes the target of Rename (F2) and Delete. */
    public void selectDeadline(Deadline d) {
        selection = d;
    }

    /** Current workload warnings, for the Deadlines screen, Today and the start-up note. */
    public List<Conflict> conflicts() {
        return DeadlineAnalyzer.findConflicts(library, today(), library.getDailyLimitHours());
    }

    /** "Analysis 2 · Power series, Multivariable limits": topics grouped under their subject. */
    public String topicLabel(Deadline d) {
        Map<String, List<String>> bySubject = new LinkedHashMap<>();
        for (UUID id : d.getTopicIds()) {
            library.findTopic(id).ifPresent(t -> bySubject
                    .computeIfAbsent(library.subjectOf(t).map(Subject::getName).orElse("?"), k -> new ArrayList<>())
                    .add(t.getName()));
        }
        if (bySubject.isEmpty()) return "\u2013";
        List<String> parts = new ArrayList<>();
        bySubject.forEach((subject, names) -> parts.add(subject + "  \u00b7  " + String.join(", ", names)));
        return String.join(";  ", parts);
    }

    private static String trimHours(double h) {
        return h == Math.rint(h) ? String.valueOf((long) h) : String.valueOf(h);
    }

    // --------------------------------------------------------------- study

    public Scheduler getScheduler() {
        return scheduler;
    }

    /**
     * Switches algorithm. This is the whole of the Strategy pattern's payoff: one assignment,
     * and every later review uses the new rules. Cards keep their state, so switching back
     * and forth loses nothing; each algorithm reads the fields it needs.
     */
    public void setSchedulerType(SchedulerType type) {
        if (type == library.getSchedulerType()) return;
        library.setSchedulerType(type);
        scheduler = Scheduler.of(type);
        changed("Scheduling with " + scheduler.name());
        if (selection != null) select(selection); // a shown card's interval previews change
    }

    /** The cards due today, most urgent first; a study session works through them. */
    public ReviewQueue dueQueue(Subject subject) {
        return ReviewQueue.build(library, today(), subject);
    }

    /** The session in progress, or {@code null}. At most one runs at a time. */
    private ReviewSession session;

    /** A subject choice in the start dialog; {@code null} subject means all subjects. */
    private record SubjectChoice(Subject subject, String label) {
        @Override public String toString() { return label; }
    }

    /** A session length choice; 0 means every due card. */
    /** A daily limit choice in Settings. */
    private record HoursChoice(double hours) {
        @Override public String toString() { return trimHours(hours) + " hours a day"; }
    }

    private static final HoursChoice[] LIMITS = {
            new HoursChoice(2), new HoursChoice(3), new HoursChoice(4), new HoursChoice(5),
            new HoursChoice(6), new HoursChoice(8)};

    private record LengthChoice(int cards) {
        @Override public String toString() { return cards == 0 ? "All due cards" : cards + " cards"; }
    }

    private static final LengthChoice[] LENGTHS = {
            new LengthChoice(10), new LengthChoice(20), new LengthChoice(50), new LengthChoice(0)};

    /**
     * Use case UC3. Asks which subject and how many cards (two combo boxes, both preset
     * so Enter starts at once), builds the queue and hands the session to the study screen.
     */
    public void startSession() {
        if (session != null) return;
        LocalDate day = today();
        if (library.getDueCards(day).isEmpty()) {
            frame.flash("Nothing is due today.");
            return;
        }

        List<SubjectChoice> subjects = new ArrayList<>();
        subjects.add(new SubjectChoice(null, "All subjects  \u00b7  " + library.getDueCards(day).size() + " due"));
        SubjectChoice preset = subjects.get(0);
        Subject selected = subjectOfSelection();
        for (Subject s : library.getSubjects()) {
            long due = library.getCards(s).stream().filter(c -> c.isDue(day)).count();
            if (due == 0) continue;
            SubjectChoice choice = new SubjectChoice(s, s.getName() + "  \u00b7  " + due + " due");
            subjects.add(choice);
            if (s.equals(selected)) preset = choice;
        }

        FormDialog d = new FormDialog(frame, "Start review", "Start");
        JComboBox<SubjectChoice> subject = d.addCombo("Subject", preset, subjects.toArray(SubjectChoice[]::new));
        JComboBox<LengthChoice> length = d.addCombo("Session length",
                new LengthChoice(library.getSessionLength()), LENGTHS);
        if (d.open(() -> null) == 0) return;

        Subject chosen = ((SubjectChoice) subject.getSelectedItem()).subject();
        int cards = ((LengthChoice) length.getSelectedItem()).cards();
        session = new ReviewSession(ReviewQueue.build(library, day, chosen), scheduler, day, cards,
                chosen, LocalDateTime.now());
        selection = null;
        frame.showStudy(session);
    }

    /** UC5: one answer. The session reschedules the card; the screen shows what comes next. */
    public void rate(Rating rating) {
        if (session == null) return;
        session.rate(rating);
        autoSaver.requestSave(); // every answer reschedules a card: worth keeping even if the app crashes
        if (session.isFinished()) finishSession();
        else frame.refreshCounts(); // the sidebar's due count goes down as you study
    }

    /** Esc or "End session": stop now, keeping every answer given so far. */
    public void endSession() {
        if (session != null) finishSession();
    }

    /** Closes the summary and returns to Today. */
    public void closeSummary() {
        frame.show(Screen.TODAY);
    }

    private void finishSession() {
        StudySession record = session.toRecord(LocalDateTime.now());
        session = null;
        if (record.getReviews() == 0) {          // ended before answering anything
            frame.show(Screen.TODAY);
            return;
        }
        library.addSession(record);
        autoSaver.requestSave();
        frame.refresh();
        frame.showSummary(record);
    }

    /** Leaving the study screen by navigating elsewhere ends the session quietly. */
    private void leaveSession() {
        if (session == null) return;
        StudySession record = session.toRecord(LocalDateTime.now());
        session = null;
        if (record.getReviews() > 0) {
            library.addSession(record);
            autoSaver.requestSave();
            frame.refresh();
            frame.flash("Session saved: " + record.getReviews() + " answers");
        }
    }

    public boolean isStudying() {
        return session != null;
    }

    /** UC13. Algorithm and default session length, both as combo boxes. */
    public void openSettings() {
        FormDialog d = new FormDialog(frame, "Settings", "Save");
        JComboBox<SchedulerType> algorithm = d.addCombo("Scheduling algorithm",
                library.getSchedulerType(), SchedulerType.values());
        JComboBox<LengthChoice> length = d.addCombo("Default session length",
                new LengthChoice(library.getSessionLength()), LENGTHS);
        JComboBox<HoursChoice> limit = d.addCombo("Daily study limit (for workload warnings)",
                new HoursChoice(library.getDailyLimitHours()), LIMITS);
        if (d.open(() -> null) == 0) return;
        library.setSessionLength(((LengthChoice) length.getSelectedItem()).cards());
        library.setDailyLimitHours(((HoursChoice) limit.getSelectedItem()).hours());
        SchedulerType type = (SchedulerType) algorithm.getSelectedItem();
        if (type != library.getSchedulerType()) setSchedulerType(type); // also refreshes
        else changed("Settings saved");
    }

    // ---------------------------------------------------------------- file

    /** File → Save. Everything is saved automatically anyway; this saves now and says where. */
    public void save() {
        if (repository == null) {
            frame.flash("Demo mode: nothing is saved.");
            return;
        }
        if (saveQuietly()) frame.flash("Saved to " + display(repository.getFile()));
    }

    /**
     * Writes the library. On failure the data stays in memory and the student is told, so
     * they can free disk space and try again (UC12, alternative flow).
     *
     * @return true if it was written
     */
    private boolean saveQuietly() {
        if (repository == null) return false;
        try {
            repository.save(library);
            return true;
        } catch (IOException e) {
            if (frame != null) frame.flash("Could not save: " + e.getMessage());
            return false;
        }
    }

    /** Closing the window: write any pending change first, so nothing is lost. */
    public void quit() {
        leaveSession();
        autoSaver.flush();
        frame.dispose();
        System.exit(0);
    }

    /** Shown once at start-up when the save file could not be read and was moved aside. */
    public void reportStartupProblem(String message) {
        info("Your library could not be opened", message);
    }

    // ---------------------------------------------------------- import / export

    /** A subject to export, and whether to include learning progress. */
    private record ProgressChoice(boolean withProgress) {
        @Override public String toString() {
            return withProgress ? "Cards and my progress (a backup)" : "Cards only (for sharing)";
        }
    }

    private record SubjectOption(Subject subject) {
        @Override public String toString() { return subject.getName(); }
    }

    /** UC10. Choose a subject and what to include, then where to save the file. */
    public void exportDeck() {
        if (library.getSubjects().isEmpty()) {
            frame.flash("There is nothing to export yet.");
            return;
        }
        SubjectOption[] options = library.getSubjects().stream().map(SubjectOption::new).toArray(SubjectOption[]::new);
        Subject preset = subjectOfSelection();
        FormDialog d = new FormDialog(frame, "Export deck", "Choose file\u2026");
        JComboBox<SubjectOption> subject = d.addCombo("Subject", preset == null ? null : new SubjectOption(preset), options);
        JComboBox<ProgressChoice> what = d.addCombo("Include", new ProgressChoice(false),
                new ProgressChoice(false), new ProgressChoice(true));
        if (d.open(() -> null) == 0) return;

        Subject s = ((SubjectOption) subject.getSelectedItem()).subject();
        boolean progress = ((ProgressChoice) what.getSelectedItem()).withProgress();
        Path file = frame.chooseDeckFile(true, s.getName() + DECK_EXTENSION);
        if (file == null) return;
        if (!file.getFileName().toString().endsWith(DECK_EXTENSION)) {
            file = file.resolveSibling(file.getFileName() + DECK_EXTENSION);
        }
        DeckFile.Deck deck = DeckFile.snapshot(library, s, progress);
        try {
            DeckFile.write(deck, file);
            frame.flash("Exported " + plural(deck.cardCount(), "card") + " to " + file.getFileName());
        } catch (IOException e) {
            info("Export failed", "The deck could not be written: " + e.getMessage());
        }
    }

    /** UC11. Read a deck; if its subject name is taken, ask whether to merge or add a copy. */
    public void importDeck() {
        Path file = frame.chooseDeckFile(false, null);
        if (file == null) return;
        DeckFile.Deck deck;
        try {
            deck = DeckFile.read(file);
        } catch (CorruptFileException e) {
            info("This deck can't be imported", e.getMessage() + " Nothing was changed.");
            return;
        }

        Subject existing = library.getSubjects().stream()
                .filter(s -> s.getName().equalsIgnoreCase(deck.subjectName())).findFirst().orElse(null);
        DeckFile.ImportResult result;
        if (existing == null) {
            result = DeckFile.addAsNew(library, deck, deck.subjectName());
        } else {
            String copyName = DeckFile.freeName(library, deck.subjectName());
            String merge = "Merge into \u201c" + existing.getName() + "\u201d (skip cards I already have)";
            String copy = "Import as \u201c" + copyName + "\u201d";
            FormDialog d = new FormDialog(frame, "You already have " + existing.getName(), "Import");
            d.addMessage("The deck contains " + plural(deck.topics().size(), "topic") + " and "
                    + plural(deck.cardCount(), "card") + ".");
            JComboBox<String> how = d.addCombo("How to import", merge, merge, copy);
            if (d.open(() -> null) == 0) return;
            result = merge.equals(how.getSelectedItem())
                    ? DeckFile.mergeInto(library, deck, existing)
                    : DeckFile.addAsNew(library, deck, copyName);
        }
        treeModel.fireStructureChanged();
        frame.expandSubjects();
        changed("Imported " + plural(result.cards(), "card") + " into " + result.subject().getName());
        select(result.subject());
    }

    public static final String DECK_EXTENSION = ".sdeck";

    /** "~/.sturge/library.sfg" rather than the full home path. */
    private static String display(Path file) {
        String home = System.getProperty("user.home");
        String p = file.toAbsolutePath().toString();
        return p.startsWith(home) ? "~" + p.substring(home.length()) : p;
    }

    /** A styled message with a single OK button. */
    private void info(String heading, String message) {
        FormDialog d = new FormDialog(frame, heading, "OK");
        d.addMessage(message);
        d.hideCancel();
        d.open(() -> null);
    }

    // ---------------------------------------------------------------- help

    public void showShortcuts() { frame.showShortcuts(); }
    public void showAbout() { frame.showAbout(); }

    // ------------------------------------------------------------- helpers

    /**
     * Turns a model operation into a dialog submit function: success → {@code null},
     * a broken rule → its message, which the dialog shows under the fields.
     */
    private static Supplier<String> attempt(Runnable change) {
        return () -> {
            try {
                change.run();
                return null;
            } catch (IllegalArgumentException e) {
                return e.getMessage() + ".";
            }
        };
    }

    private boolean confirm(String heading, String message, String action) {
        FormDialog d = new FormDialog(frame, heading, action, FlatButton.Kind.DANGER);
        d.addMessage(message);
        return d.open(() -> null) > 0;
    }

    /** After any change: redraw counts, the Today screen and the status line, and save soon. */
    private void changed(String message) {
        autoSaver.requestSave();
        frame.refresh();
        frame.flash(message);
    }

    private Subject subjectOfSelection() {
        if (selection instanceof Subject s) return s;
        if (selection instanceof Topic t) return library.subjectOf(t).orElse(null);
        if (selection instanceof Flashcard c) {
            return library.topicOf(c).flatMap(library::subjectOf).orElse(null);
        }
        List<Subject> all = library.getSubjects();
        return all.size() == 1 ? all.get(0) : null; // only one possible answer
    }

    private Topic topicOfSelection() {
        if (selection instanceof Topic t) return t;
        if (selection instanceof Flashcard c) return library.topicOf(c).orElse(null);
        return null;
    }

    private static String plural(int n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

}
