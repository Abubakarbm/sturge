package hu.bme.sturge.view;

/** The top-level screens; the sidebar lists them and the main area shows one at a time. */
public enum Screen {
    TODAY("Today"),
    LIBRARY("Library"),
    DEADLINES("Deadlines"),
    HISTORY("History"),
    DASHBOARD("Dashboard");

    private final String title;

    Screen(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
