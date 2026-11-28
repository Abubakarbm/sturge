package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.scheduler.DeadlineAnalyzer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The landing screen. It answers the three questions a student opens the app with:
 * how much is due, what is coming up, and where the work is concentrated.
 */
public class TodayView extends Page {

    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final int WARN_DAYS = 7;

    private final AppController controller;
    private final JPanel body = Page.column();
    private final FlatButton start;

    public TodayView(AppController controller) {
        super("Today");
        this.controller = controller;
        start = new FlatButton("Start review", FlatButton.Kind.PRIMARY);
        start.addActionListener(e -> controller.startSession());
        addAction(start);
        setBody(body);
    }

    public void refresh() {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        setSubtitle(LONG.format(today));
        body.removeAll();

        if (lib.getSubjects().isEmpty()) {
            start.setVisible(false);
            body.add(emptyState());
            body.revalidate();
            body.repaint();
            return;
        }

        List<Flashcard> due = lib.getDueCards(today);
        long fresh = due.stream().filter(Flashcard::isNew).count();
        List<Deadline> soon = lib.getDeadlines(today, today.plusDays(14)).stream()
                .filter(d -> !d.isCompleted()).toList();
        start.setVisible(true);
        start.setEnabled(!due.isEmpty());

        body.add(stats(
                new String[]{String.valueOf(due.size()), String.valueOf(fresh), String.valueOf(soon.size())},
                new String[]{"cards due", "of them new", "deadlines in 14 days"}));
        int warnings = controller.conflicts().size();
        if (warnings > 0) {
            body.add(Box.createVerticalStrut(6 * Theme.U));
            body.add(warningLink(warnings));
        }
        body.add(Box.createVerticalStrut(12 * Theme.U));
        body.add(columns(upcoming(lib, today), dueBySubject(lib, today)));
        body.revalidate();
        body.repaint();
    }

    // ----------------------------------------------------------------- stats

    private JComponent stats(String[] values, String[] labels) {
        JPanel row = new JPanel(new GridLayout(1, values.length));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(640, 72));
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
            cell.setBorder(BorderFactory.createEmptyBorder(0, first ? 0 : 6 * Theme.U, 0, 0));
            JLabel number = Page.label(values[i], 32f, Theme.Weight.MEDIUM, Theme.INK);
            JLabel caption = Page.label(labels[i], Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2);
            cell.add(number, BorderLayout.CENTER);
            cell.add(caption, BorderLayout.SOUTH);
            row.add(cell);
        }
        return row;
    }

    // -------------------------------------------------------------- layout

    private JComponent columns(JComponent left, JComponent right) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.NORTHWEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 0.58;
        c.insets = new Insets(0, 0, 0, 12 * Theme.U);
        p.add(left, c);
        c.gridx = 1;
        c.weightx = 0.42;
        c.insets = new Insets(0, 0, 0, 0);
        p.add(right, c);
        return p;
    }

    // ------------------------------------------------------ coming up list

    private JComponent upcoming(StudyLibrary lib, LocalDate today) {
        JPanel col = Page.column();
        col.add(Page.sectionTitle("Coming up"));
        List<Deadline> list = lib.getUpcomingDeadlines(today, 6);
        if (list.isEmpty()) {
            col.add(Page.label("No open deadlines.", Theme.BODY, Theme.Weight.REGULAR, Theme.INK_3));
        }
        for (Deadline d : list) {
            col.add(new DeadlineRow(d, subjectName(lib, d), today));
        }
        return col;
    }

    private static String subjectName(StudyLibrary lib, Deadline d) {
        return d.getTopicIds().stream().findFirst()
                .flatMap(lib::findTopic).flatMap(lib::subjectOf)
                .map(Subject::getName).orElse("");
    }

    /** Date · title over subject and type · days left. One hairline above each row. */
    private static final class DeadlineRow extends JComponent {
        private final String date, title, meta, left;
        private final boolean warn;

        DeadlineRow(Deadline d, String subject, LocalDate today) {
            long days = d.daysUntilDue(today);
            date = SHORT.format(d.getDueDate());
            title = d.getName();
            meta = subject.isEmpty() ? d.getType().toString() : subject + "  ·  " + d.getType();
            left = days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days";
            warn = days <= WARN_DAYS;
            setAlignmentX(LEFT_ALIGNMENT);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(360, 58); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 58); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            int w = getWidth();
            g2.setColor(Theme.RULE);
            g2.fillRect(0, 0, w, 1);

            g2.setFont(Theme.sans(Theme.BODY));
            int top = 24;
            g2.setColor(Theme.INK_2);
            g2.drawString(date, 0, top);

            g2.setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.BODY));
            g2.setColor(Theme.INK);
            g2.drawString(title, 92, top);

            g2.setFont(Theme.sans(Theme.SMALL));
            g2.setColor(Theme.INK_3);
            g2.drawString(meta, 92, top + 18);

            g2.setFont(Theme.sans(warn ? Theme.Weight.MEDIUM : Theme.Weight.REGULAR, Theme.BODY));
            g2.setColor(warn ? Theme.WARN : Theme.INK_2);
            g2.drawString(left, w - g2.getFontMetrics().stringWidth(left), top);
            g2.dispose();
        }
    }

    // ------------------------------------------------------ due by subject

    private JComponent dueBySubject(StudyLibrary lib, LocalDate today) {
        JPanel col = Page.column();
        col.add(Page.sectionTitle("Due by subject"));
        List<String> names = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (Subject s : lib.getSubjects()) {
            names.add(s.getName());
            counts.add((int) lib.getCards(s).stream().filter(c -> c.isDue(today)).count());
        }
        int max = counts.stream().mapToInt(Integer::intValue).max().orElse(0);
        for (int i = 0; i < names.size(); i++) {
            col.add(new BarRow(names.get(i), counts.get(i), max));
        }
        return col;
    }

    /** Name, a thin proportional bar, the count. The bar is the only colour on the screen. */
    private static final class BarRow extends JComponent {
        private final String name;
        private final int count, max;

        BarRow(String name, int count, int max) {
            this.name = name;
            this.count = count;
            this.max = max;
            setAlignmentX(LEFT_ALIGNMENT);
        }

        @Override public Dimension getPreferredSize() { return new Dimension(260, 40); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 40); }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.smooth(g);
            int w = getWidth();
            g2.setColor(Theme.RULE);
            g2.fillRect(0, 0, w, 1);

            g2.setFont(Theme.sans(Theme.BODY));
            FontMetrics fm = g2.getFontMetrics();
            int baseline = 25;
            String c = String.valueOf(count);
            g2.setColor(count == 0 ? Theme.INK_3 : Theme.INK_2);
            g2.drawString(c, w - fm.stringWidth(c), baseline);

            int barX = w * 3 / 5, barW = w - barX - 36;
            g2.setColor(Theme.INK);
            g2.drawString(fit(name, fm, barX - 16), 0, baseline);

            int y = baseline - 5;
            g2.setColor(Theme.RULE);
            g2.fillRoundRect(barX, y, barW, 4, 4, 4);
            if (max > 0 && count > 0) {
                g2.setColor(Theme.ACCENT);
                g2.fillRoundRect(barX, y, Math.max(4, barW * count / max), 4, 4, 4);
            }
            g2.dispose();
        }

        private static String fit(String s, FontMetrics fm, int max) {
            if (fm.stringWidth(s) <= max) return s;
            while (s.length() > 1 && fm.stringWidth(s + "…") > max) s = s.substring(0, s.length() - 1);
            return s + "…";
        }
    }

    // ----------------------------------------------------------- warnings

    /** "● 2 workload warnings in the next 30 days. See Deadlines": one line, clickable. */
    private JComponent warningLink(int count) {
        String text = count + (count == 1 ? " workload warning" : " workload warnings") + " in the next "
                + DeadlineAnalyzer.HORIZON_DAYS + " days.";
        JComponent line = new JComponent() {
            private boolean hover;
            {
                setAlignmentX(LEFT_ALIGNMENT);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                    @Override public void mouseClicked(MouseEvent e) { controller.navigate(Screen.DEADLINES); }
                });
            }

            @Override public Dimension getPreferredSize() { return new Dimension(400, 24); }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 24); }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Theme.smooth(g);
                g2.setColor(Theme.WARN);
                g2.fillOval(1, 8, 7, 7);
                g2.setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.BODY));
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(Theme.INK);
                g2.drawString(text, 18, 16);
                int x = 18 + fm.stringWidth(text) + 8;
                g2.setFont(Theme.sans(Theme.BODY));
                g2.setColor(hover ? Theme.INK : Theme.INK_2);
                g2.drawString("See Deadlines", x, 16);
                if (hover) g2.fillRect(x, 18, g2.getFontMetrics().stringWidth("See Deadlines"), 1);
                g2.dispose();
            }
        };
        return line;
    }

    // --------------------------------------------------------- empty state

    private JComponent emptyState() {
        JPanel col = Page.column();
        col.add(Box.createVerticalStrut(4 * Theme.U));
        col.add(Page.label("Nothing to review yet.", 15f, Theme.Weight.MEDIUM, Theme.INK));
        col.add(Box.createVerticalStrut(2 * Theme.U));
        col.add(Page.label("Add a subject, give it topics and cards, and they show up here when they are due.",
                Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2));
        col.add(Box.createVerticalStrut(6 * Theme.U));
        FlatButton add = new FlatButton("New subject", FlatButton.Kind.PRIMARY);
        add.setAlignmentX(LEFT_ALIGNMENT);
        add.addActionListener(e -> controller.newSubject());
        col.add(add);
        return col;
    }
}
