package hu.bme.sturge.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One chapter or lecture of a subject: free-text notes plus its flashcards. */
public class Topic extends StudyItem {

    private static final long serialVersionUID = 1L;

    private String notes = "";
    private final List<Flashcard> cards = new ArrayList<>();

    public Topic(String name) {
        super(name);
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes == null ? "" : notes;
    }

    public Flashcard addCard(String question, String answer) {
        Flashcard card = new Flashcard(this, question, answer);
        cards.add(card);
        return card;
    }

    public boolean removeCard(Flashcard card) {
        return cards.remove(card);
    }

    public List<Flashcard> getCards() {
        return Collections.unmodifiableList(cards);
    }
}
