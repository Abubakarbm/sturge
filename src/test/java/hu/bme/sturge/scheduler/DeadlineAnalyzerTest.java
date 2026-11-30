package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Workload estimate and collision detection, on a library with no cards unless a test adds them. */
class DeadlineAnalyzerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 24);
    private static final double EPS = 1e-9;

    private StudyLibrary lib;

    @BeforeEach
    void setUp() {
        lib = new StudyLibrary();
    }

    private Deadline add(String name, int inDays, double hours) {
        Deadline d = new Deadline(name, DeadlineType.HOMEWORK, TODAY.plusDays(inDays), hours);
        lib.addDeadline(d);
        return d;
    }

    // ------------------------------------------------------------ workload

    @Test
    void effortIsSpreadOverTheSevenDaysBefore() {
        add("Exam", 10, 14);
        NavigableMap<LocalDate, Double> w = DeadlineAnalyzer.workload(lib, TODAY, 14);
        assertEquals(0, w.get(TODAY.plusDays(2)), EPS, "more than a week before: nothing yet");
        assertEquals(2, w.get(TODAY.plusDays(3)), EPS, "14 h over days 3..9 = 2 h a day");
        assertEquals(2, w.get(TODAY.plusDays(9)), EPS);
        assertEquals(0, w.get(TODAY.plusDays(10)), EPS, "nothing on the day itself");
    }

    @Test
    void aCloseDeadlineSqueezesItsEffortIntoTheDaysLeft() {
        add("Homework", 2, 3);
        NavigableMap<LocalDate, Double> w = DeadlineAnalyzer.workload(lib, TODAY, 7);
        assertEquals(1.5, w.get(TODAY), EPS);
        assertEquals(1.5, w.get(TODAY.plusDays(1)), EPS);
    }

    @Test
    void aDeadlineDueTodayIsWorkedOnToday() {
        add("Quiz", 0, 2);
        assertEquals(2, DeadlineAnalyzer.workload(lib, TODAY, 3).get(TODAY), EPS);
    }

    @Test
    void totalHoursAreNeverLost() {
        add("A", 3, 5);
        add("B", 12, 7);
        double sum = DeadlineAnalyzer.workload(lib, TODAY, 30).values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(12, sum, EPS);
    }

    @Test
    void dueCardsAddReviewTimeAndOverdueOnesCountToday() {
        Topic t = lib.addTopic(lib.addSubject("Analysis 2"), "Series");
        for (int i = 0; i < 120; i++) {
            Flashcard c = lib.addCard(t, "q" + i, "a");
            c.setDueDate(i < 60 ? TODAY.minusDays(3) : TODAY.plusDays(1));
        }
        NavigableMap<LocalDate, Double> w = DeadlineAnalyzer.workload(lib, TODAY, 3);
        assertEquals(0.5, w.get(TODAY), EPS, "60 cards x 30 s = 30 min");
        assertEquals(0.5, w.get(TODAY.plusDays(1)), EPS);
    }

    @Test
    void cardsDueCountsEachDayAndPutsOverdueCardsToday() {
        Topic t = lib.addTopic(lib.addSubject("Analysis 2"), "Series");
        for (int i = 0; i < 5; i++) lib.addCard(t, "q" + i, "a").setDueDate(TODAY.minusDays(2));
        for (int i = 0; i < 3; i++) lib.addCard(t, "r" + i, "a").setDueDate(TODAY.plusDays(4));
        NavigableMap<LocalDate, Integer> due = DeadlineAnalyzer.cardsDue(lib, TODAY, 7);
        assertEquals(5, (int) due.get(TODAY));
        assertEquals(3, (int) due.get(TODAY.plusDays(4)));
        assertEquals(0, (int) due.get(TODAY.plusDays(1)));
        assertEquals(7, due.size());
    }

    @Test
    void theMapHoldsEveryDayInOrderEvenEmptyOnes() {
        NavigableMap<LocalDate, Double> w = DeadlineAnalyzer.workload(lib, TODAY, 30);
        assertEquals(30, w.size());
        assertEquals(TODAY, w.firstKey());
        assertEquals(TODAY.plusDays(29), w.lastKey());
    }

    // ------------------------------------------------------------ clusters

    @Test
    void deadlinesTwoDaysApartFormACluster() {
        Deadline a = add("Homework", 3, 1);
        Deadline b = add("Midterm", 5, 1);
        List<Conflict> c = DeadlineAnalyzer.clusters(lib, TODAY);
        assertEquals(1, c.size());
        assertEquals(List.of(a, b), c.get(0).deadlines());
        assertEquals(TODAY.plusDays(3), c.get(0).from());
        assertEquals(TODAY.plusDays(5), c.get(0).to());
    }

    @Test
    void threeDaysApartIsNotACluster() {
        add("Homework", 3, 1);
        add("Midterm", 6, 1);
        assertTrue(DeadlineAnalyzer.clusters(lib, TODAY).isEmpty());
    }

    @Test
    void clustersChainThroughCloseNeighbours() {
        add("Spec", 2, 1);
        add("Quiz", 4, 1);
        add("Midterm", 5, 1);
        add("Far away", 20, 1);
        List<Conflict> c = DeadlineAnalyzer.clusters(lib, TODAY);
        assertEquals(1, c.size());
        assertEquals(3, c.get(0).deadlines().size(), "2-4 and 4-5 are close, so all three belong together");
    }

    @Test
    void completedAndPastDeadlinesAreIgnored() {
        add("Done", 3, 1).setCompleted(true);
        add("Open", 4, 1);
        add("Last week", -5, 1);
        add("Also last week", -4, 1);
        assertTrue(DeadlineAnalyzer.clusters(lib, TODAY).isEmpty());
    }

    // ------------------------------------------------------------ overloads

    @Test
    void daysOverTheLimitAreOneWarningNamingTheirDeadlines() {
        Deadline big = add("Big project", 3, 15);   // 5 h a day on days 0, 1, 2
        add("Later", 25, 1);                        // nowhere near
        List<Conflict> c = DeadlineAnalyzer.overloads(lib, TODAY, 4);
        assertEquals(1, c.size(), "three neighbouring days become one warning");
        assertEquals(TODAY, c.get(0).from());
        assertEquals(TODAY.plusDays(2), c.get(0).to());
        assertEquals(5, c.get(0).hours(), EPS);
        assertEquals(List.of(big), c.get(0).deadlines());
    }

    @Test
    void exactlyAtTheLimitIsFine() {
        add("Project", 2, 8);                       // 4 h a day for 2 days
        assertTrue(DeadlineAnalyzer.overloads(lib, TODAY, 4).isEmpty());
    }

    @Test
    void aLowerLimitFindsMoreWarnings() {
        add("Project", 2, 8);
        assertEquals(1, DeadlineAnalyzer.findConflicts(lib, TODAY, 3).size());
    }

    @Test
    void describeReadsAsASentence() {
        add("Homework 3", 3, 1);
        add("Midterm", 3, 1);
        String text = DeadlineAnalyzer.clusters(lib, TODAY).get(0).describe(4);
        assertTrue(text.startsWith("Homework 3 and Midterm are due on the same day"), text);
    }
}
