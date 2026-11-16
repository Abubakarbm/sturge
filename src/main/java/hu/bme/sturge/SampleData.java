package hu.bme.sturge;

import hu.bme.sturge.model.Deadline;
import hu.bme.sturge.model.DeadlineType;
import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import java.time.LocalDate;

/** A small, believable library for demos and screenshots (run the app with {@code --demo}). */
final class SampleData {

    private SampleData() {
    }

    static StudyLibrary create() {
        LocalDate today = LocalDate.now();
        StudyLibrary lib = new StudyLibrary();

        Subject analysis = lib.addSubject("Analysis 2");
        Topic series = topic(lib, analysis, "Power series", 14, today, 9, 3);
        Topic multi = topic(lib, analysis, "Multivariable limits", 11, today, 6, 2);
        topic(lib, analysis, "Double integrals", 9, today, 3, 0);

        Subject java = lib.addSubject("Basics of Programming 3");
        topic(lib, java, "Collections framework", 12, today, 4, 1);
        Topic swing = topic(lib, java, "Swing and events", 10, today, 5, 3);
        topic(lib, java, "Serialization", 6, today, 0, 0);

        Subject digital = lib.addSubject("Digital Design");
        Topic fsm = topic(lib, digital, "Finite state machines", 8, today, 2, 0);
        topic(lib, digital, "Timing analysis", 7, today, 1, 0);

        Subject prob = lib.addSubject("Probability Theory");
        Topic cond = topic(lib, prob, "Conditional probability", 10, today, 4, 1);
        topic(lib, prob, "Discrete distributions", 13, today, 2, 2);

        Deadline mid = new Deadline("Analysis 2 midterm", DeadlineType.MIDTERM, today.plusDays(5), 8);
        mid.coverTopic(series);
        mid.coverTopic(multi);
        lib.addDeadline(mid);

        Deadline spec = new Deadline("Homework specification", DeadlineType.HOMEWORK, today.plusDays(2), 3);
        spec.coverTopic(swing);
        lib.addDeadline(spec);

        Deadline hw = new Deadline("Homework 3", DeadlineType.HOMEWORK, today.plusDays(9), 4);
        hw.coverTopic(cond);
        lib.addDeadline(hw);

        Deadline dd = new Deadline("Digital Design midterm", DeadlineType.MIDTERM, today.plusDays(12), 6);
        dd.coverTopic(fsm);
        lib.addDeadline(dd);

        Deadline fin = new Deadline("Java homework submission", DeadlineType.HOMEWORK, today.plusDays(34), 20);
        fin.coverTopic(swing);
        lib.addDeadline(fin);

        return lib;
    }

    /** A topic with {@code total} cards: {@code due} due today, of which {@code fresh} never reviewed. */
    private static Topic topic(StudyLibrary lib, Subject s, String name, int total,
                               LocalDate today, int due, int fresh) {
        Topic t = lib.addTopic(s, name);
        for (int i = 0; i < total; i++) {
            Flashcard c = t.addCard(name + " — question " + (i + 1), "Answer " + (i + 1));
            boolean isDue = i < due;
            boolean isFresh = i < fresh;
            if (!isFresh) {
                c.addReview(new ReviewLog(today.minusDays(3 + i), Rating.GOOD, 3 + i, 2.5));
                c.setDueDate(isDue ? today.minusDays(i % 3) : today.plusDays(1 + i));
            }
        }
        return t;
    }
}
