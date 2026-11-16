package hu.bme.sturge.view;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreePath;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The tree model is plain logic (no window is opened), so it can be tested like any class.
 * A recording listener stands in for the JTree and captures the events it would receive.
 */
class LibraryTreeModelTest {

    private StudyLibrary lib;
    private LibraryTreeModel model;
    private Subject analysis;
    private Topic series;
    private Flashcard card;
    private final List<String> events = new ArrayList<>();
    private TreeModelEvent last;

    @BeforeEach
    void setUp() {
        lib = new StudyLibrary();
        analysis = lib.addSubject("Analysis 2");
        lib.addSubject("Probability");
        series = lib.addTopic(analysis, "Power series");
        card = lib.addCard(series, "Radius of convergence?", "1 / limsup |a_n|^(1/n)");
        model = new LibraryTreeModel(lib);
        model.addTreeModelListener(new TreeModelListener() {
            @Override public void treeNodesChanged(TreeModelEvent e) { record("changed", e); }
            @Override public void treeNodesInserted(TreeModelEvent e) { record("inserted", e); }
            @Override public void treeNodesRemoved(TreeModelEvent e) { record("removed", e); }
            @Override public void treeStructureChanged(TreeModelEvent e) { record("structure", e); }
        });
    }

    private void record(String kind, TreeModelEvent e) {
        events.add(kind);
        last = e;
    }

    @Test
    void structureMirrorsTheLibrary() {
        assertSame(lib, model.getRoot());
        assertEquals(2, model.getChildCount(lib));
        assertSame(analysis, model.getChild(lib, 0));
        assertSame(series, model.getChild(analysis, 0));
        assertSame(card, model.getChild(series, 0));
        assertEquals(0, model.getIndexOfChild(analysis, series));
        assertEquals(-1, model.getIndexOfChild(analysis, card), "a card is not a direct child of a subject");
    }

    @Test
    void onlyCardsAreLeaves() {
        assertTrue(model.isLeaf(card));
        assertFalse(model.isLeaf(series), "an empty topic is still a folder, not a leaf");
        assertFalse(model.isLeaf(lib.getSubjects().get(1)));
    }

    @Test
    void pathToACardRunsThroughItsTopicAndSubject() {
        TreePath p = model.pathTo(card);
        assertArrayEquals(new Object[]{lib, analysis, series, card}, p.getPath());
    }

    @Test
    void insertEventNamesTheParentAndTheNewIndex() {
        Topic second = lib.addTopic(analysis, "Taylor series");
        model.fireInserted(analysis, second);
        assertEquals(List.of("inserted"), events);
        assertArrayEquals(new Object[]{lib, analysis}, last.getTreePath().getPath());
        assertArrayEquals(new int[]{1}, last.getChildIndices());
    }

    @Test
    void removeEventCarriesTheIndexTheChildHadBeforeRemoval() {
        Flashcard second = lib.addCard(series, "Second?", "Yes");
        model.removeAndFire(series, second, () -> lib.removeCard(second));
        assertEquals(List.of("removed"), events);
        assertArrayEquals(new int[]{1}, last.getChildIndices());
        assertEquals(1, model.getChildCount(series));
    }

    @Test
    void renameFiresAChangeForThatNodeOnly() {
        lib.renameTopic(series, "Power and Taylor series");
        model.fireChanged(series);
        assertEquals(List.of("changed"), events);
        assertArrayEquals(new Object[]{lib, analysis}, last.getTreePath().getPath());
        assertArrayEquals(new int[]{0}, last.getChildIndices());
    }
}
