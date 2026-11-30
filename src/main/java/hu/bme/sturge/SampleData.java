package hu.bme.sturge;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.StudySession;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

/** A small, believable library for demos and screenshots (run the app with {@code --demo}). */
final class SampleData {

    private SampleData() {
    }

    static StudyLibrary create() {
        LocalDate today = LocalDate.now();
        StudyLibrary lib = new StudyLibrary();

        Subject analysis = lib.addSubject("Analysis 2");
        Topic series = topic(lib, analysis, "Power series", 14, today, 9, 3,
                "What is the radius of convergence of Σ aₙxⁿ?", "R = 1 / limsup |aₙ|^(1/n)  (Cauchy–Hadamard).",
                "Can a power series converge on the boundary |x| = R?", "It may or may not; each boundary point has to be checked separately.",
                "Taylor series of eˣ around 0?", "Σ xⁿ / n!, converging for every real x.",
                "Is a power series continuous inside its disc of convergence?", "Yes. It converges uniformly on every closed disc |x| ≤ r < R, so its sum is continuous there.",
                "How do you differentiate a power series?", "Term by term: Σ n·aₙxⁿ⁻¹. The radius of convergence stays the same.");
        Topic multi = topic(lib, analysis, "Multivariable limits", 11, today, 6, 2);
        topic(lib, analysis, "Double integrals", 9, today, 3, 0);

        Subject java = lib.addSubject("Basics of Programming 3");
        topic(lib, java, "Collections framework", 12, today, 4, 1,
                "When would you choose a TreeMap over a HashMap?", "When keys must stay sorted, or you need range queries such as subMap, headMap or ceilingKey.",
                "What must hold for objects used as HashMap keys?", "equals and hashCode must be consistent and must not change while the object is in the map.",
                "What does a PriorityQueue's iterator return?", "Elements in no particular order. Only poll() and peek() respect the priority order.",
                "LinkedHashMap vs HashMap?", "LinkedHashMap also keeps insertion order (or access order), at the cost of a little memory.");
        Topic swing = topic(lib, java, "Swing and events", 10, today, 5, 3);
        topic(lib, java, "Serialization", 6, today, 0, 0);

        Subject digital = lib.addSubject("Digital Design");
        Topic fsm = topic(lib, digital, "Finite state machines", 8, today, 2, 0);
        topic(lib, digital, "Timing analysis", 7, today, 1, 0);

        Subject prob = lib.addSubject("Probability Theory");
        Topic cond = topic(lib, prob, "Conditional probability", 10, today, 4, 1);
        topic(lib, prob, "Discrete distributions", 13, today, 2, 2);

        Deadline mid = new Deadline("Analysis 2 midterm", DeadlineType.MIDTERM, today.plusDays(5), 10);
        mid.coverTopic(series);
        mid.coverTopic(multi);
        lib.addDeadline(mid);

        Deadline spec = new Deadline("Homework specification", DeadlineType.HOMEWORK, today.plusDays(2), 3);
        spec.coverTopic(swing);
        lib.addDeadline(spec);

        // Two days after the specification and one before the midterm: the demo's deadline cluster.
        Deadline quiz = new Deadline("Probability quiz", DeadlineType.OTHER, today.plusDays(4), 2);
        quiz.coverTopic(cond);
        lib.addDeadline(quiz);

        Deadline hw = new Deadline("Homework 3", DeadlineType.HOMEWORK, today.plusDays(9), 4);
        hw.coverTopic(cond);
        lib.addDeadline(hw);

        Deadline dd = new Deadline("Digital Design midterm", DeadlineType.MIDTERM, today.plusDays(12), 6);
        dd.coverTopic(fsm);
        lib.addDeadline(dd);

        Deadline fin = new Deadline("Java homework submission", DeadlineType.HOMEWORK, today.plusDays(34), 20);
        fin.coverTopic(swing);
        lib.addDeadline(fin);

        addSessions(lib, today);
        return lib;
    }

    /**
     * Two weeks of past sessions for the History screen. Fixed numbers rather than random
     * ones, so the demo looks the same every time it runs.
     */
    private static void addSessions(StudyLibrary lib, LocalDate today) {
        Subject[] subjects = lib.getSubjects().toArray(Subject[]::new);
        int[][] rows = {
                // days ago, hour, subject (-1 = all), minutes, again, hard, good, easy
                {13, 18, 0, 14, 4, 6, 18, 2},
                {12, 9, 1, 8, 1, 3, 12, 4},
                {10, 20, -1, 22, 9, 8, 24, 3},
                {9, 17, 2, 6, 3, 2, 7, 0},
                {7, 19, 0, 18, 5, 7, 21, 5},
                {6, 8, 3, 11, 2, 4, 13, 3},
                {4, 21, -1, 25, 6, 9, 30, 8},
                {3, 18, 1, 9, 1, 2, 14, 6},
                {1, 19, 0, 16, 3, 5, 19, 6},
        };
        for (int[] r : rows) {
            Map<Rating, Integer> counts = new EnumMap<>(Rating.class);
            counts.put(Rating.AGAIN, r[4]);
            counts.put(Rating.HARD, r[5]);
            counts.put(Rating.GOOD, r[6]);
            counts.put(Rating.EASY, r[7]);
            int cards = r[5] + r[6] + r[7]; // every card is finished once; Again answers are repeats
            lib.addSession(new StudySession(today.minusDays(r[0]).atTime(r[1], 10),
                    Duration.ofMinutes(r[3]).plusSeconds(25), r[2] < 0 ? null : subjects[r[2]], cards, counts));
        }
    }

    /**
     * Gives a card one of four believable review histories, so the Dashboard's "hardest cards"
     * and the interval chart have something to show. Every history ends with the same last
     * interval (3 + i days), so due dates and the workload estimate don't depend on the pattern.
     */
    private static void addHistory(Flashcard c, LocalDate today, int i, int pattern) {
        int last = 3 + i;
        switch (pattern) {
            case 0 -> { // easy: remembered every time
                c.addReview(new ReviewLog(today.minusDays(9 + i), Rating.GOOD, 1, 2.5));
                c.addReview(new ReviewLog(today.minusDays(8 + i), Rating.GOOD, 6, 2.5));
                c.addReview(new ReviewLog(today.minusDays(2 + i), Rating.EASY, last, 2.6));
                setState(c, 3, last, 2.6);
            }
            case 1 -> { // normal
                c.addReview(new ReviewLog(today.minusDays(9 + i), Rating.HARD, 1, 2.36));
                c.addReview(new ReviewLog(today.minusDays(8 + i), Rating.GOOD, 6, 2.36));
                c.addReview(new ReviewLog(today.minusDays(2 + i), Rating.GOOD, last, 2.36));
                setState(c, 3, last, 2.36);
            }
            case 2 -> { // a little hard
                c.addReview(new ReviewLog(today.minusDays(10 + i), Rating.HARD, 1, 2.36));
                c.addReview(new ReviewLog(today.minusDays(9 + i), Rating.HARD, 6, 2.22));
                c.addReview(new ReviewLog(today.minusDays(2 + i), Rating.GOOD, last, 2.22));
                setState(c, 3, last, 2.22);
            }
            default -> { // struggled: forgotten twice before it stuck
                c.addReview(new ReviewLog(today.minusDays(16 + i), Rating.GOOD, 1, 2.5));
                c.addReview(new ReviewLog(today.minusDays(15 + i), Rating.AGAIN, 1, 2.5));
                c.addReview(new ReviewLog(today.minusDays(14 + i), Rating.HARD, 1, 2.36));
                c.addReview(new ReviewLog(today.minusDays(13 + i), Rating.AGAIN, 1, 2.36));
                c.addReview(new ReviewLog(today.minusDays(12 + i), Rating.HARD, 1, 2.22));
                c.addReview(new ReviewLog(today.minusDays(11 + i), Rating.HARD, 6, 2.08));
                c.addReview(new ReviewLog(today.minusDays(2 + i), Rating.HARD, last, 1.94));
                setState(c, 4, last, 1.94);
            }
        }
    }

    private static void setState(Flashcard c, int repetitions, int interval, double ease) {
        c.setRepetitions(repetitions);
        c.setIntervalDays(interval);
        c.setEaseFactor(ease);
    }

    /** A topic with {@code total} cards: {@code due} due today, of which {@code fresh} never reviewed. */
    private static Topic topic(StudyLibrary lib, Subject s, String name, int total,
                               LocalDate today, int due, int fresh, String... qa) {
        Topic t = lib.addTopic(s, name);
        t.setNotes(qa.length == 0 ? "" : "Lecture notes for " + name + ".");
        for (int i = 0; i < total; i++) {
            boolean real = 2 * i + 1 < qa.length;
            Flashcard c = real
                    ? t.addCard(qa[2 * i], qa[2 * i + 1])
                    : t.addCard(name + ": practice question " + (i + 1), "Answer to practice question " + (i + 1) + ".");
            boolean isDue = i < due;
            boolean isFresh = i < fresh;
            if (!isFresh) {
                addHistory(c, today, i, (i + name.length() + 2) % 4);
                c.setDueDate(isDue ? today.minusDays(i % 3) : today.plusDays(1 + i));
            }
        }
        return t;
    }
}
