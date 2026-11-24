package hu.bme.sturge.controller;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudyItem;
import hu.bme.sturge.model.SchedulerType;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import hu.bme.sturge.scheduler.ReviewQueue;
import hu.bme.sturge.scheduler.ReviewSession;
import hu.bme.sturge.scheduler.Scheduler;
import hu.bme.sturge.view.FlatButton;
import hu.bme.sturge.view.FormDialog;
import hu.bme.sturge.view.LibraryTreeModel;
import hu.bme.sturge.view.MainFrame;
import hu.bme.sturge.view.Screen;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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

    public AppController(StudyLibrary library) {
        this.library = library;
        this.treeModel = new LibraryTreeModel(library);
        this.scheduler = Scheduler.of(library.getSchedulerType());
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
        // page while the user types would throw away the caret. Phase 7 saves here.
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
        }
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

    /** The cards due today, most urgent first. Phase 4's study session consumes it. */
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
        if (d.open(() -> null) == 0) return;
        library.setSessionLength(((LengthChoice) length.getSelectedItem()).cards());
        SchedulerType type = (SchedulerType) algorithm.getSelectedItem();
        if (type != library.getSchedulerType()) setSchedulerType(type); // also refreshes
        else changed("Settings saved");
    }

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

    /** After any change: redraw counts, the Today screen and the status line. */
    private void changed(String message) {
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

    private void notYet(String what, int phase) {
        frame.flash(what + " arrives in phase " + phase + ".");
    }
}
