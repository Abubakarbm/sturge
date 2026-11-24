package hu.bme.sturge.model;

/**
 * Which spaced-repetition algorithm the student has chosen. The library stores one of
 * these constants (an enum is serialised as just its name), so the choice is saved.
 *
 * <p>It lives in {@code model} as plain data, with no reference to the scheduler classes.
 * {@code Scheduler.of(type)} in the {@code scheduler} package turns it into an algorithm.
 * That keeps package dependencies one-way, scheduler → model, never back.
 */
public enum SchedulerType {
    SM2("SM-2"),
    LEITNER("Leitner boxes");

    private final String label;

    SchedulerType(String label) {
        this.label = label;
    }

    /** Shown in menus and, from phase 4, in the settings combo box. */
    @Override
    public String toString() {
        return label;
    }
}
