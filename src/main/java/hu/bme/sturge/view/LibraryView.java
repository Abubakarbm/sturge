package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyItem;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import hu.bme.sturge.scheduler.LeitnerScheduler;
import hu.bme.sturge.scheduler.Scheduler;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Library screen. One page, four layouts, chosen by what is selected:
 *
 * <table>
 *   <tr><td>nothing</td><td>all subjects</td></tr>
 *   <tr><td>a subject</td><td>its topics</td></tr>
 *   <tr><td>a topic</td><td>its notes and its cards</td></tr>
 *   <tr><td>a card</td><td>question, answer, schedule and review history</td></tr>
 * </table>
 *
 * <p>The view only reads the model. Every button calls a method on {@link AppController},
 * which changes the model and then asks this view to {@link #refresh()}.
 */
public class LibraryView extends Page {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final AppController controller;
    private final ScrollColumn body = new ScrollColumn();
    private StudyItem shown;

    public LibraryView(AppController controller) {
        super("Library");
        this.controller = controller;
        setBody(Page.scroll(body));
    }

    /** Shows {@code item}, or the overview when it is {@code null}. */
    public void show(StudyItem item) {
        shown = item;
        rebuild();
    }

    /** Re-reads the model; falls back to the overview if the shown item was deleted. */
    public void refresh() {
        if (shown != null && !controller.getLibrary().contains(shown)) shown = null;
        rebuild();
    }

    private void rebuild() {
        clearActions();
        body.removeAll();
        if (shown instanceof Subject s) showSubject(s);
        else if (shown instanceof Topic t) showTopic(t);
        else if (shown instanceof Flashcard c) showCard(c);
        else showOverview();
        body.revalidate();
        body.repaint();
    }

    // ------------------------------------------------------------ overview

    private void showOverview() {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        setTitle("Library");
        int n = lib.getSubjects().size();
        setSubtitle(n == 0 ? "No subjects yet." : count(n, "subject") + "  ·  " + count(lib.getAllCards().size(), "card"));
        addAction(primary("New subject", controller::newSubject));

        if (n == 0) {
            body.add(hint("A subject is one course, like Analysis 2. Give it topics, then add cards to the topics."));
            return;
        }
        body.add(Page.sectionTitle("Subjects"));
        for (Subject s : lib.getSubjects()) {
            List<Flashcard> cards = lib.getCards(s);
            long due = cards.stream().filter(c -> c.isDue(today)).count();
            String meta = count(lib.getTopics(s).size(), "topic") + "  ·  " + count(cards.size(), "card");
            body.add(new ListRow(s.getName(), meta, dueText(due), dueColor(due), () -> controller.select(s)));
        }
        body.add(rule());
    }

    // ------------------------------------------------------------- subject

    private void showSubject(Subject s) {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        setTitle(s.getName());
        List<Flashcard> cards = lib.getCards(s);
        String code = s.getCode().isEmpty() ? "" : s.getCode() + "  ·  ";
        setSubtitle(code + count(lib.getTopics(s).size(), "topic") + "  ·  " + count(cards.size(), "card"));
        addAction(quiet("Rename", () -> controller.rename(s)));
        addAction(quiet("Delete", () -> controller.delete(s)));
        addAction(primary("New topic", () -> controller.newTopic(s)));

        if (lib.getTopics(s).isEmpty()) {
            body.add(hint("No topics yet. A topic is one chapter or lecture of the subject."));
            return;
        }
        body.add(Page.sectionTitle("Topics"));
        for (Topic t : lib.getTopics(s)) {
            long due = t.getCards().stream().filter(c -> c.isDue(today)).count();
            body.add(new ListRow(t.getName(), count(t.getCards().size(), "card"), dueText(due), dueColor(due),
                    () -> controller.select(t)));
        }
        body.add(rule());
    }

    // --------------------------------------------------------------- topic

    private void showTopic(Topic t) {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        Subject subject = lib.subjectOf(t).orElseThrow();
        long due = t.getCards().stream().filter(c -> c.isDue(today)).count();
        setTitle(t.getName());
        setSubtitle(subject.getName() + "  ·  " + count(t.getCards().size(), "card") + "  ·  " + due + " due");

        addAction(quiet("Rename", () -> controller.rename(t)));
        if (lib.getSubjects().size() > 1) {
            FlatButton move = quiet("Move", null);
            move.addActionListener(e -> moveMenu(t, subject).show(move, 0, move.getHeight() + 4));
            addAction(move);
        }
        addAction(quiet("Delete", () -> controller.delete(t)));
        addAction(primary("New card", () -> controller.newFlashcard(t)));

        body.add(Page.sectionTitle("Notes"));
        body.add(notesEditor(t));
        body.add(Box.createVerticalStrut(10 * Theme.U));

        body.add(Page.sectionTitle("Cards"));
        if (t.getCards().isEmpty()) {
            body.add(hint("No cards yet. Press New card, or Ctrl+Shift+N."));
            return;
        }
        for (Flashcard c : t.getCards()) {
            body.add(new ListRow(c.getQuestion(), c.getAnswer(), cardDueText(c, today), cardDueColor(c, today),
                    () -> controller.select(c)));
        }
        body.add(rule());
    }

    private JPopupMenu moveMenu(Topic t, Subject current) {
        JPopupMenu menu = new JPopupMenu();
        for (Subject s : controller.getLibrary().getSubjects()) {
            if (s.equals(current)) continue;
            JMenuItem item = new JMenuItem(s.getName());
            item.addActionListener(e -> controller.moveTopic(t, s));
            menu.add(item);
        }
        return menu;
    }

    /**
     * Notes save as you type: every edit goes straight to the controller.
     * There is deliberately no Save button; phase 7 writes the library to disk
     * after each change, so the student never has to remember to save.
     */
    private JComponent notesEditor(Topic t) {
        JTextArea area = Fields.textArea(t.getNotes(), 6);
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { controller.updateNotes(t, area.getText()); }
            @Override public void removeUpdate(DocumentEvent e) { controller.updateNotes(t, area.getText()); }
            @Override public void changedUpdate(DocumentEvent e) { }
        });
        Fields.Frame frame = Fields.frame(area);
        frame.setPreferredSize(new Dimension(400, 150));
        frame.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
        return frame;
    }

    // ---------------------------------------------------------------- card

    private void showCard(Flashcard c) {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        Topic topic = lib.topicOf(c).orElseThrow();
        Subject subject = lib.subjectOf(topic).orElseThrow();
        setTitle("Card");
        setSubtitle(subject.getName() + "  ·  " + topic.getName());

        if (!c.isNew()) addAction(quiet("Reset progress", () -> controller.resetProgress(c)));
        addAction(quiet("Delete", () -> controller.delete(c)));
        addAction(primary("Edit", () -> controller.rename(c)));

        body.add(fieldLabel("Question"));
        body.add(prose(c.getQuestion(), 17f, Theme.INK));
        body.add(Box.createVerticalStrut(6 * Theme.U));
        body.add(fieldLabel("Answer"));
        body.add(prose(c.getAnswer(), 15f, Theme.INK));
        body.add(Box.createVerticalStrut(10 * Theme.U));

        Scheduler scheduler = controller.getScheduler();
        boolean leitner = scheduler instanceof LeitnerScheduler;
        body.add(Page.sectionTitle("Schedule"));
        body.add(stats(
                new String[]{cardDueText(c, today), c.getIntervalDays() == 0 ? "–" : count(c.getIntervalDays(), "day"),
                        leitner ? String.valueOf(c.getLeitnerBox()) : String.format(Locale.ROOT, "%.2f", c.getEaseFactor()),
                        String.valueOf(c.getHistory().size())},
                new String[]{"next review", "interval", leitner ? "box" : "ease", "reviews"}));
        body.add(Box.createVerticalStrut(10 * Theme.U));

        // What each answer would do, computed with preview(): nothing is changed by looking.
        body.add(Page.sectionTitle("If reviewed today  ·  " + scheduler.name()));
        Rating[] ratings = Rating.values();
        String[] intervals = new String[ratings.length];
        String[] labels = new String[ratings.length];
        for (int i = 0; i < ratings.length; i++) {
            intervals[i] = count(scheduler.preview(c, ratings[i], today).intervalDays(), "day");
            labels[i] = ratings[i].label();
        }
        body.add(stats(intervals, labels));
        body.add(Box.createVerticalStrut(10 * Theme.U));

        if (!c.getHistory().isEmpty()) {
            // The interval each review set, drawn as bars: growth while the card is learned,
            // a drop to 1 day after every Again.
            body.add(Page.sectionTitle("Interval after each review"));
            IntervalChart chart = new IntervalChart();
            chart.setReviews(c.getHistory());
            body.add(chart);
            body.add(Box.createVerticalStrut(10 * Theme.U));

            body.add(Page.sectionTitle("Reviews"));
            List<ReviewLog> recent = new ArrayList<>(c.getHistory());
            java.util.Collections.reverse(recent); // newest first
            for (ReviewLog r : recent.subList(0, Math.min(10, recent.size()))) {
                body.add(new ListRow(DATE.format(r.date()), null,
                        r.rating().label() + "  ·  next in " + count(r.intervalDays(), "day"), Theme.INK_2, null));
            }
            body.add(rule());
        }
    }

    /** Wrapped, read-only text that looks like a label but can be selected and copied. */
    private static JComponent prose(String text, float size, Color color) {
        JTextArea a = new JTextArea(text);
        a.setFont(Theme.sans(size));
        a.setForeground(color);
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setBorder(BorderFactory.createEmptyBorder());
        a.setAlignmentX(LEFT_ALIGNMENT);
        return a;
    }

    private static JComponent stats(String[] values, String[] labels) {
        JPanel row = new JPanel(new GridLayout(1, values.length));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(640, 56));
        for (int i = 0; i < values.length; i++) {
            final boolean first = i == 0;
            JPanel cell = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (!first) {
                        g.setColor(Theme.RULE);
                        g.fillRect(0, 4, 1, getHeight() - 8);
                    }
                }
            };
            cell.setOpaque(false);
            cell.setBorder(BorderFactory.createEmptyBorder(0, first ? 0 : 5 * Theme.U, 0, 0));
            cell.add(Page.label(values[i], 20f, Theme.Weight.MEDIUM, Theme.INK), BorderLayout.CENTER);
            cell.add(Page.label(labels[i], Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_2), BorderLayout.SOUTH);
            row.add(cell);
        }
        return row;
    }

    // -------------------------------------------------------------- helpers

    static String cardDueText(Flashcard c, LocalDate today) {
        if (c.isNew()) return "new";
        long days = c.daysUntilDue(today);
        if (days <= 0) return "due";
        if (days == 1) return "tomorrow";
        return "in " + days + " days";
    }

    static Color cardDueColor(Flashcard c, LocalDate today) {
        if (c.isNew()) return Theme.ACCENT;
        return c.isDue(today) ? Theme.INK : Theme.INK_2;
    }

    private static String dueText(long due) {
        return due == 0 ? "nothing due" : due + " due";
    }

    private static Color dueColor(long due) {
        return due == 0 ? Theme.INK_3 : Theme.INK;
    }

    private static String count(long n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    private static JComponent fieldLabel(String text) {
        JComponent l = Page.label(text, Theme.SMALL, Theme.Weight.MEDIUM, Theme.INK_2);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        return l;
    }

    private static JComponent hint(String text) {
        return Page.label(text, Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2);
    }

    /** Closes a list with the same hairline that opens each row. */
    private static JComponent rule() {
        JComponent r = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.RULE);
                g.fillRect(0, 0, getWidth(), 1);
            }
        };
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setPreferredSize(new Dimension(10, 1));
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return r;
    }

    private static FlatButton primary(String text, Runnable action) {
        FlatButton b = new FlatButton(text, FlatButton.Kind.PRIMARY);
        b.addActionListener(e -> action.run());
        return b;
    }

    private static FlatButton quiet(String text, Runnable action) {
        FlatButton b = new FlatButton(text, FlatButton.Kind.QUIET);
        if (action != null) b.addActionListener(e -> action.run());
        return b;
    }
}
