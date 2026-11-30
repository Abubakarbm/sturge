package hu.bme.sturge.scheduler;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.Rating;
import hu.bme.sturge.model.ReviewLog;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The forgetting curve R(t) = 0.9^(t / interval), checked at points computed by hand. */
class RetentionModelTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
    private static final double EPS = 1e-9;

    private Topic topic;

    @BeforeEach
    void setUp() {
        topic = new Topic("Power series");
    }

    /** A card whose last review was {@code daysAgo} days ago and set an interval of {@code interval}. */
    private Flashcard reviewed(int daysAgo, int interval) {
        Flashcard c = topic.addCard("q", "a");
        c.addReview(new ReviewLog(TODAY.minusDays(daysAgo), Rating.GOOD, interval, 2.5));
        return c;
    }

    @Test
    void recallIsFullRightAfterAReview() {
        assertEquals(1.0, RetentionModel.retention(reviewed(0, 10), TODAY).getAsDouble(), EPS);
    }

    @Test
    void recallIsNinetyPercentOnTheDueDate() {
        assertEquals(0.9, RetentionModel.retention(reviewed(10, 10), TODAY).getAsDouble(), EPS);
    }

    @Test
    void oneMoreIntervalMultipliesByNinetyPercentAgain() {
        assertEquals(0.81, RetentionModel.retention(reviewed(20, 10), TODAY).getAsDouble(), EPS);
    }

    @Test
    void aLongIntervalFadesMoreSlowly() {
        double shortOne = RetentionModel.retention(reviewed(5, 1), TODAY).getAsDouble();
        double longOne = RetentionModel.retention(reviewed(5, 30), TODAY).getAsDouble();
        assertTrue(longOne > shortOne, "a well-learned card is remembered longer");
        assertEquals(Math.pow(0.9, 5), shortOne, EPS);
    }

    @Test
    void onlyTheLastReviewCounts() {
        Flashcard c = reviewed(40, 1);
        c.addReview(new ReviewLog(TODAY.minusDays(6), Rating.GOOD, 6, 2.5));
        assertEquals(0.9, RetentionModel.retention(c, TODAY).getAsDouble(), EPS);
    }

    @Test
    void aNewCardHasNoEstimate() {
        assertFalse(RetentionModel.retention(topic.addCard("q", "a"), TODAY).isPresent());
    }

    @Test
    void theAverageSkipsNewCards() {
        Flashcard due = reviewed(10, 10);          // 0.9
        Flashcard fresh = reviewed(0, 10);         // 1.0
        Flashcard never = topic.addCard("new", "a");
        assertEquals(0.95, RetentionModel.average(List.of(due, fresh, never), TODAY).getAsDouble(), EPS);
        assertEquals(2, RetentionModel.learned(List.of(due, fresh, never)));
    }

    @Test
    void theForecastHasOneFallingValuePerDay() {
        NavigableMap<LocalDate, Double> f = RetentionModel.forecast(List.of(reviewed(0, 5)), TODAY, 30);
        assertEquals(30, f.size());
        assertEquals(1.0, f.firstEntry().getValue(), EPS);
        assertEquals(0.9, f.get(TODAY.plusDays(5)), EPS);
        Double previous = null;
        for (double v : f.values()) {
            if (previous != null) assertTrue(v < previous, "recall only falls when nothing is reviewed");
            previous = v;
        }
    }

    @Test
    void noReviewedCardsMeansAnEmptyForecast() {
        assertTrue(RetentionModel.forecast(List.of(topic.addCard("q", "a")), TODAY, 30).isEmpty());
    }
}
