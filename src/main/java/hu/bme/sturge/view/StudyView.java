package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import hu.bme.sturge.scheduler.ReviewSession;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The study screen. It shows one of three states, and only displays them: every decision
 * (which card, what a rating does, when it ends) belongs to {@link ReviewSession}.
 *
 * <pre>
 *   QUESTION --Space / Show answer--> ANSWER --1..4 / click--> QUESTION (next card)
 *                                        \--- last card ---> SUMMARY --Enter / Done--> Today
 *   Esc in any state ends the session early; what was answered is kept.
 * </pre>
 *
 * Keys are bound with {@code WHEN_IN_FOCUSED_WINDOW}, and the screen takes the keyboard
 * focus when a session starts, so no other component (such as the tree) can intercept them.
 */
public class StudyView extends Page {

    private enum State { QUESTION, ANSWER, SUMMARY }

    private final AppController controller;
    private final Progress progress = new Progress();
    private final JLabel where = Page.label("", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3);
    private final JTextArea question = prose(22f, Theme.INK);
    private final JTextArea answer = prose(17f, Theme.INK);
    private final JComponent divider = rule();
    private final JPanel actions = new JPanel();
    private final FlatButton show = new FlatButton("Show answer", FlatButton.Kind.PRIMARY);
    private final FlatButton end = new FlatButton("End session", FlatButton.Kind.QUIET);
    private final Map<Rating, RatingButton> buttons = new EnumMap<>(Rating.class);
    private final JPanel ratingRow = new JPanel(new GridLayout(1, 4, 3 * Theme.U, 0));
    private final JLabel hint = Page.label("", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3);
    private final JPanel card = Page.column();
    private final JPanel summary = Page.column();

    private ReviewSession session;
    private State state = State.QUESTION;

    public StudyView(AppController controller) {
        super("Review");
        this.controller = controller;

        show.setFocusable(false);
        end.setFocusable(false);
        show.addActionListener(e -> reveal());
        end.addActionListener(e -> controller.endSession());
        addAction(end);

        for (Rating r : Rating.values()) {
            RatingButton b = new RatingButton(r, () -> rate(r));
            buttons.put(r, b);
            ratingRow.add(b);
        }
        ratingRow.setOpaque(false);
        ratingRow.setMaximumSize(new Dimension(640, 60));
        ratingRow.setAlignmentX(LEFT_ALIGNMENT);

        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        actions.setAlignmentX(LEFT_ALIGNMENT);

        card.setMaximumSize(new Dimension(720, Integer.MAX_VALUE));
        card.add(progress);
        card.add(Box.createVerticalStrut(8 * Theme.U));
        card.add(where);
        card.add(Box.createVerticalStrut(3 * Theme.U));
        card.add(question);
        card.add(Box.createVerticalStrut(6 * Theme.U));
        card.add(divider);
        card.add(Box.createVerticalStrut(6 * Theme.U));
        card.add(answer);
        card.add(Box.createVerticalStrut(10 * Theme.U));
        card.add(actions);
        card.add(Box.createVerticalStrut(3 * Theme.U));
        card.add(hint);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        JPanel stack = Page.column();
        stack.add(card);
        stack.add(summary);
        body.add(stack, BorderLayout.NORTH);
        setBody(body);

        bindKeys();
        // The screen itself takes the keyboard focus during a session (see start()).
        setFocusable(true);
    }

    // ---------------------------------------------------------------- keys

    private void bindKeys() {
        InputMap in = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        bind(in, KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "reveal", () -> {
            if (state == State.QUESTION) reveal();
        });
        bind(in, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "enter", () -> {
            if (state == State.QUESTION) reveal();
            else if (state == State.SUMMARY) controller.closeSummary();
        });
        bind(in, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "end", () -> {
            if (state == State.SUMMARY) controller.closeSummary();
            else controller.endSession();
        });
        for (Rating r : Rating.values()) {
            int key = KeyEvent.VK_1 + r.ordinal();
            Runnable press = () -> {
                if (state == State.ANSWER) rate(r);
            };
            bind(in, KeyStroke.getKeyStroke(key, 0), "rate" + r, press);
            bind(in, KeyStroke.getKeyStroke(KeyEvent.VK_NUMPAD1 + r.ordinal(), 0), "rateNum" + r, press);
        }
    }

    /**
     * A window-wide binding would otherwise grab Space and 1–4 everywhere in the window,
     * so typing a space in the topic notes would do nothing. The action reports itself
     * <em>disabled</em> unless this screen is showing; Swing then treats the key as
     * unhandled and delivers it normally.
     */
    private void bind(InputMap in, KeyStroke key, String name, Runnable action) {
        in.put(key, name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public boolean isEnabled() {
                return isShowing();
            }

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // ------------------------------------------------------- called by controller

    /** Starts showing {@code s}. */
    public void start(ReviewSession s) {
        session = s;
        setTitle("Review");
        summary.setVisible(false);
        card.setVisible(true);
        end.setVisible(true);
        showQuestion();
        // Take the focus from whatever had it, usually the sidebar tree. A JTree binds Space
        // itself, and Swing asks the focused component before any window-wide binding, so
        // with the tree focused Space would never reach this screen. invokeLater: wait until
        // the start dialog has closed and the main window is active again.
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    /** Shows the end-of-session summary for the finished session. */
    public void showSummary(StudySession record) {
        state = State.SUMMARY;
        end.setVisible(false);
        card.setVisible(false);
        setTitle("Session complete");
        setSubtitle(record.getSubjectName() + "  ·  " + duration(record.getLength()));

        summary.removeAll();
        summary.add(stats(
                new String[]{String.valueOf(record.getCards()), String.valueOf(record.getReviews()),
                        Math.round(record.getAccuracy() * 100) + "%", duration(record.getLength())},
                new String[]{"cards", "answers", "not Again", "time"}));
        summary.add(Box.createVerticalStrut(10 * Theme.U));
        summary.add(Page.sectionTitle("Answers"));
        String[] counts = new String[4];
        String[] labels = new String[4];
        for (Rating r : Rating.values()) {
            counts[r.ordinal()] = String.valueOf(record.count(r));
            labels[r.ordinal()] = r.label();
        }
        summary.add(stats(counts, labels));
        summary.add(Box.createVerticalStrut(10 * Theme.U));
        FlatButton done = new FlatButton("Done", FlatButton.Kind.PRIMARY);
        done.setFocusable(false);
        done.setAlignmentX(LEFT_ALIGNMENT);
        done.addActionListener(e -> controller.closeSummary());
        summary.add(done);
        summary.add(Box.createVerticalStrut(3 * Theme.U));
        summary.add(Page.label("Enter to close", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3));
        summary.setVisible(true);
        summary.revalidate();
        repaint();
    }

    // -------------------------------------------------------------- states

    private void showQuestion() {
        state = State.QUESTION;
        Flashcard c = session.current();
        Topic topic = controller.getLibrary().topicOf(c).orElse(null);
        Subject subject = topic == null ? null : controller.getLibrary().subjectOf(topic).orElse(null);
        where.setText((subject == null ? "" : subject.getName() + "  ·  ")
                + (topic == null ? "" : topic.getName()) + (c.isNew() ? "  ·  new card" : ""));
        question.setText(c.getQuestion());
        answer.setText(c.getAnswer());
        answer.setVisible(false);
        divider.setVisible(false);

        actions.removeAll();
        show.setAlignmentX(LEFT_ALIGNMENT);
        actions.add(show);
        hint.setText("Space to show the answer  ·  Esc to end");
        updateProgress();
        card.revalidate();
        repaint();
    }

    private void reveal() {
        if (state != State.QUESTION) return;
        state = State.ANSWER;
        answer.setVisible(true);
        divider.setVisible(true);
        for (Rating r : Rating.values()) buttons.get(r).setIntervalDays(session.previewDays(r));
        actions.removeAll();
        actions.add(ratingRow);
        hint.setText("1 Again  ·  2 Hard  ·  3 Good  ·  4 Easy");
        card.revalidate();
        repaint();
    }

    private void rate(Rating r) {
        if (state != State.ANSWER) return;
        controller.rate(r);
        if (!session.isFinished()) showQuestion();
    }

    private void updateProgress() {
        int done = session.done(), left = session.remaining();
        progress.set(done, done + left);
        setSubtitle(left == 1 ? "Last card" : left + " cards left");
    }

    // -------------------------------------------------------------- pieces

    /** A 4-pixel bar: how much of the session is done. */
    private static final class Progress extends JComponent {
        private int done, total;

        Progress() {
            setAlignmentX(LEFT_ALIGNMENT);
        }

        void set(int done, int total) {
            this.done = done;
            this.total = total;
            repaint();
        }

        @Override public Dimension getPreferredSize() { return new Dimension(400, 4); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 4); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            g2.setColor(Theme.RULE);
            g2.fillRoundRect(0, 0, getWidth(), 4, 4, 4);
            if (total > 0 && done > 0) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(0, 0, Math.max(4, getWidth() * done / total), 4, 4, 4);
            }
            g2.dispose();
        }
    }

    private static JTextArea prose(float size, Color color) {
        JTextArea a = new JTextArea();
        a.setFont(Theme.sans(size));
        a.setForeground(color);
        a.setEditable(false);
        a.setFocusable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setBorder(BorderFactory.createEmptyBorder());
        a.setAlignmentX(LEFT_ALIGNMENT);
        return a;
    }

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

    private static JComponent stats(String[] values, String[] labels) {
        JPanel row = new JPanel(new GridLayout(1, values.length));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(640, 64));
        for (int i = 0; i < values.length; i++) {
            final boolean first = i == 0;
            JPanel cell = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (!first) {
                        g.setColor(Theme.RULE);
                        g.fillRect(0, 6, 1, getHeight() - 12);
                    }
                }
            };
            cell.setOpaque(false);
            cell.setBorder(BorderFactory.createEmptyBorder(0, first ? 0 : 5 * Theme.U, 0, 0));
            cell.add(Page.label(values[i], 26f, Theme.Weight.MEDIUM, Theme.INK), BorderLayout.CENTER);
            cell.add(Page.label(labels[i], Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_2), BorderLayout.SOUTH);
            row.add(cell);
        }
        return row;
    }

    /** "45 s", "4 min", "1 h 05 min". */
    public static String duration(Duration d) {
        long s = d.getSeconds();
        if (s < 60) return s + " s";
        long min = s / 60;
        if (min < 60) return min + " min";
        return String.format(Locale.ROOT, "%d h %02d min", min / 60, min % 60);
    }
}
