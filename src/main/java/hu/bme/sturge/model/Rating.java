package hu.bme.sturge.model;

/** The four self-ratings of recall, mapped to SM-2 quality grades (0–5 scale). */
public enum Rating {
    AGAIN(0, "Again"),
    HARD(3, "Hard"),
    GOOD(4, "Good"),
    EASY(5, "Easy");

    private final int quality;
    private final String label;

    Rating(int quality, String label) {
        this.quality = quality;
        this.label = label;
    }

    public int quality() {
        return quality;
    }

    public String label() {
        return label;
    }

    /** SM-2 treats a grade below 3 as a failed recall. */
    public boolean isLapse() {
        return quality < 3;
    }
}
