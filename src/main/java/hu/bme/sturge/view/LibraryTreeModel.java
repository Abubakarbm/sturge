package hu.bme.sturge.view;

import hu.bme.sturge.model.Flashcard;
import hu.bme.sturge.model.StudyLibrary;
import hu.bme.sturge.model.Subject;
import hu.bme.sturge.model.Topic;

import javax.swing.event.EventListenerList;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import java.util.List;

/**
 * Adapts {@link StudyLibrary} to Swing's {@link TreeModel} interface, so a {@code JTree}
 * can display the library directly.
 *
 * <p>Why not {@code DefaultTreeModel}? That class needs a parallel tree of
 * {@code DefaultMutableTreeNode} wrappers, which must be rebuilt or kept in sync by hand
 * every time the library changes. Here the tree's nodes <em>are</em> the model objects:
 * <pre>
 *   StudyLibrary (root, hidden)
 *   └── Subject
 *       └── Topic
 *           └── Flashcard (leaf)
 * </pre>
 * The JTree asks this class "how many children does X have, and which is the n-th?",
 * and the answers come straight from the library. Nothing is copied.
 *
 * <p>The one duty this class adds is telling the JTree when something changed. Each
 * {@code fire…} method sends a {@link TreeModelEvent} naming the parent node and the
 * child indices, so the tree redraws only that part and keeps its expanded rows.
 */
public class LibraryTreeModel implements TreeModel {

    private final StudyLibrary library;
    private final EventListenerList listeners = new EventListenerList();

    public LibraryTreeModel(StudyLibrary library) {
        this.library = library;
    }

    // ------------------------------------------------------------ TreeModel

    @Override
    public Object getRoot() {
        return library;
    }

    @Override
    public Object getChild(Object parent, int index) {
        return children(parent).get(index);
    }

    @Override
    public int getChildCount(Object parent) {
        return children(parent).size();
    }

    @Override
    public boolean isLeaf(Object node) {
        return node instanceof Flashcard;
    }

    @Override
    public int getIndexOfChild(Object parent, Object child) {
        if (parent == null || child == null) return -1;
        return children(parent).indexOf(child);
    }

    /** The tree never edits labels in place (renaming goes through a dialog), so this is never called. */
    @Override
    public void valueForPathChanged(TreePath path, Object newValue) {
        throw new UnsupportedOperationException("Rename through AppController");
    }

    /** One switch over the four node types answers every structural question above. */
    private List<?> children(Object node) {
        if (node instanceof StudyLibrary lib) return lib.getSubjects();
        if (node instanceof Subject s) return library.getTopics(s);
        if (node instanceof Topic t) return t.getCards();
        return List.of();
    }

    // ---------------------------------------------------------------- paths

    /**
     * The path from the root to {@code node}, e.g. [library, subject, topic, card].
     * A JTree addresses nodes by path, not by object, so every event and every
     * programmatic selection needs one.
     */
    public TreePath pathTo(Object node) {
        if (node == null || node == library) return new TreePath(library);
        if (node instanceof Subject s) {
            return new TreePath(new Object[]{library, s});
        }
        if (node instanceof Topic t) {
            Subject s = library.subjectOf(t).orElseThrow();
            return new TreePath(new Object[]{library, s, t});
        }
        if (node instanceof Flashcard c) {
            Topic t = library.findTopic(c.getTopicId()).orElseThrow();
            Subject s = library.subjectOf(t).orElseThrow();
            return new TreePath(new Object[]{library, s, t, c});
        }
        throw new IllegalArgumentException("Not a tree node: " + node);
    }

    // --------------------------------------------------------------- events

    /** Call after {@code child} was added under {@code parent}. */
    public void fireInserted(Object parent, Object child) {
        int index = getIndexOfChild(parent, child);
        TreeModelEvent e = new TreeModelEvent(this, pathTo(parent), new int[]{index}, new Object[]{child});
        for (TreeModelListener l : listeners.getListeners(TreeModelListener.class)) l.treeNodesInserted(e);
    }

    /** Call after {@code node} changed how it looks (renamed, edited). Its children are untouched. */
    public void fireChanged(Object node) {
        TreePath path = pathTo(node);
        TreePath parent = path.getParentPath();
        TreeModelEvent e = parent == null
                ? new TreeModelEvent(this, path)
                : new TreeModelEvent(this, parent, new int[]{getIndexOfChild(parent.getLastPathComponent(), node)},
                new Object[]{node});
        for (TreeModelListener l : listeners.getListeners(TreeModelListener.class)) l.treeNodesChanged(e);
    }

    /**
     * Removing is the awkward case: the event must carry the index the child <em>had</em>,
     * which no longer exists once it is gone. So the caller passes the removal itself as a
     * {@code Runnable}; this method records the index, runs it, then fires.
     */
    public void removeAndFire(Object parent, Object child, Runnable removal) {
        TreePath parentPath = pathTo(parent);
        int index = getIndexOfChild(parent, child);
        removal.run();
        TreeModelEvent e = new TreeModelEvent(this, parentPath, new int[]{index}, new Object[]{child});
        for (TreeModelListener l : listeners.getListeners(TreeModelListener.class)) l.treeNodesRemoved(e);
    }

    /** For changes too large to describe node by node (moving a topic, importing a deck). */
    public void fireStructureChanged() {
        TreeModelEvent e = new TreeModelEvent(this, new TreePath(library));
        for (TreeModelListener l : listeners.getListeners(TreeModelListener.class)) l.treeStructureChanged(e);
    }

    @Override
    public void addTreeModelListener(TreeModelListener l) {
        listeners.add(TreeModelListener.class, l);
    }

    @Override
    public void removeTreeModelListener(TreeModelListener l) {
        listeners.remove(TreeModelListener.class, l);
    }
}
