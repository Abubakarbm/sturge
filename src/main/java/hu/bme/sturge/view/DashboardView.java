package hu.bme.sturge.view;

import hu.bme.sturge.controller.AppController;
import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import hu.bme.sturge.scheduler.DeadlineAnalyzer;
import hu.bme.sturge.scheduler.RetentionModel;

import javax.swing.Box;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.OptionalDouble;
import java.util.TreeMap;

/**
 * The Dashboard (use case UC8): how much the student would still recall, and how heavy
 * the next 30 days are.
 *
 * <pre>
 *   [ subject combo ]                                       (top right)
 *   87% recall today | 82% in 7 days | 71% in 30 days | 64 cards learned
 *   Recall if you stop reviewing today   ── RetentionChart ──
 *   Next 30 days  ── WorkloadHeatmap ──      Hardest cards  ── ListRows ──
 * </pre>
 *
 * The subject filter applies to the recall figures, the chart and the hardest cards.
 * The heatmap always shows every subject: a busy day is busy whichever course it is for.
 */
public class DashboardView extends Page {

    public static final int FORECAST_DAYS = 30;
    private static final int HARDEST = 6;

    /** A choice in the subject combo; {@code null} subject means all subjects. */
    private record SubjectChoice(Subject subject) {
        @Override public String toString() { return subject == null ? "All subjects" : subject.getName(); }
    }

    private final AppController controller;
    private final JComboBox<SubjectChoice> filter = Fields.comboBox(new SubjectChoice(null));
    private final ScrollColumn body = new ScrollColumn();
    private final RetentionChart retention = new RetentionChart();
    private final WorkloadHeatmap heatmap = new WorkloadHeatmap();
    private boolean updating;

    public DashboardView(AppController controller) {
        super("Dashboard");
        this.controller = controller;
        setSubtitle("Estimated recall, and the next 30 days of work.");

        Fields.Frame frame = Fields.frame(filter);
        frame.setPreferredSize(new Dimension(220, frame.getPreferredSize().height));
        frame.setMaximumSize(frame.getPreferredSize());
        filter.addActionListener(e -> {
            if (!updating) rebuild();
        });
        addAction(frame);

        retention.setAlignmentX(LEFT_ALIGNMENT);
        heatmap.setAlignmentX(LEFT_ALIGNMENT);
        setBody(Page.scroll(body));
    }

    /** Re-reads the library: rebuilds the subject list (keeping the choice), then the page. */
    public void refresh() {
        Object chosen = filter.getSelectedItem();
        updating = true;
        filter.removeAllItems();
        filter.addItem(new SubjectChoice(null));
        for (Subject s : controller.getLibrary().getSubjects()) filter.addItem(new SubjectChoice(s));
        filter.setSelectedItem(chosen);                        // records compare by value, so this finds it
        if (filter.getSelectedIndex() < 0) filter.setSelectedIndex(0);
        updating = false;
        rebuild();
    }

    private void rebuild() {
        StudyLibrary lib = controller.getLibrary();
        LocalDate today = controller.today();
        SubjectChoice choice = (SubjectChoice) filter.getSelectedItem();
        Subject subject = choice == null ? null : choice.subject();
        List<Flashcard> cards = subject == null ? lib.getAllCards() : lib.getCards(subject);

        body.removeAll();
        body.add(figures(cards, today));
        body.add(Box.createVerticalStrut(10 * Theme.U));

        body.add(Page.sectionTitle("Recall if you stop reviewing today"));
        body.add(Page.label("Assumes 90% recall when a card falls due, fading exponentially since its last review.",
                Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3));
        body.add(Box.createVerticalStrut(3 * Theme.U));
        retention.setForecast(RetentionModel.forecast(cards, today, FORECAST_DAYS));
        body.add(retention);
        body.add(Box.createVerticalStrut(10 * Theme.U));

        body.add(columns(workloadColumn(lib, today), hardestColumn(lib, cards)));
        body.revalidate();
        body.repaint();
    }

    // --------------------------------------------------------------- pieces

    private JComponent figures(List<Flashcard> cards, LocalDate today) {
        return Page.stats(
                new String[]{pct(RetentionModel.average(cards, today)),
                        pct(RetentionModel.average(cards, today.plusDays(7))),
                        pct(RetentionModel.average(cards, today.plusDays(FORECAST_DAYS - 1))),
                        String.valueOf(RetentionModel.learned(cards))},
                new String[]{"recall today", "in a week", "in 30 days", "cards learned"},
                32f);
    }

    private JComponent workloadColumn(StudyLibrary lib, LocalDate today) {
        NavigableMap<LocalDate, Double> hours = DeadlineAnalyzer.workload(lib, today, FORECAST_DAYS);
        Map<LocalDate, List<Deadline>> byDay = new TreeMap<>();
        for (Deadline d : lib.getDeadlines(today, today.plusDays(FORECAST_DAYS - 1))) {
            if (!d.isCompleted()) byDay.computeIfAbsent(d.getDueDate(), k -> new ArrayList<>()).add(d);
        }
        heatmap.setData(hours, DeadlineAnalyzer.cardsDue(lib, today, FORECAST_DAYS), byDay, lib.getDailyLimitHours());

        JPanel col = Page.column();
        col.add(Page.sectionTitle("Next 30 days"));
        col.add(Page.label(String.format(Locale.ROOT, "Estimated hours a day, all subjects. Your limit: %s h.",
                        trim(lib.getDailyLimitHours())), Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3));
        col.add(Box.createVerticalStrut(4 * Theme.U));
        col.add(heatmap);
        return col;
    }

    /**
     * The reviewed cards with the lowest ease: the ones SM-2 has found hardest. Clicking one
     * opens it in the Library, where its interval chart shows how it has gone.
     */
    private JComponent hardestColumn(StudyLibrary lib, List<Flashcard> cards) {
        JPanel col = Page.column();
        col.add(Page.sectionTitle("Hardest cards"));
        List<Flashcard> hardest = cards.stream()
                .filter(c -> !c.isNew())
                .sorted(Comparator.comparingDouble(Flashcard::getEaseFactor)
                        .thenComparing(c -> -c.getHistory().size()))
                .limit(HARDEST)
                .toList();
        if (hardest.isEmpty()) {
            col.add(Page.label("No reviewed cards yet.", Theme.BODY, Theme.Weight.REGULAR, Theme.INK_3));
            return col;
        }
        for (Flashcard c : hardest) {
            Topic t = lib.topicOf(c).orElse(null);
            long forgotten = c.getHistory().stream().filter(r -> r.rating() == Rating.AGAIN).count();
            String meta = (t == null ? "" : t.getName())
                    + (forgotten == 0 ? "" : "  \u00b7  forgotten " + forgotten + (forgotten == 1 ? " time" : " times"));
            String ease = String.format(Locale.ROOT, "ease %.2f", c.getEaseFactor());
            col.add(new ListRow(c.getQuestion(), meta, ease, Theme.INK_2, () -> controller.select(c)));
        }
        return col;
    }

    private static JComponent columns(JComponent left, JComponent right) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.NORTHWEST;
        c.gridy = 0;
        c.gridx = 0;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 12 * Theme.U);
        p.add(left, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 0, 0);
        p.add(right, c);
        return p;
    }

    private static String pct(OptionalDouble v) {
        return v.isPresent() ? Math.round(v.getAsDouble() * 100) + "%" : "–";
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
