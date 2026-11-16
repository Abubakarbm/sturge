package hu.bme.sturge.model;

public enum DeadlineType {
    HOMEWORK("Homework"),
    MIDTERM("Midterm"),
    EXAM("Exam"),
    OTHER("Other");

    private final String label;

    DeadlineType(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
