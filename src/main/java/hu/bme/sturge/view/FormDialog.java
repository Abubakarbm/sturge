package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The one dialog class behind every "New…", "Rename…", "Edit…" and "Delete…" in the app.
 *
 * <p>A dialog is built by adding fields, then opened with a <em>submit</em> function.
 * When the user presses the primary button, the dialog calls that function:
 * <ul>
 *   <li>it returns {@code null} → the action succeeded and the dialog closes;</li>
 *   <li>it returns a message → the message is shown under the fields in rust and the
 *       dialog stays open with the user's input intact.</li>
 * </ul>
 * This keeps validation where the rules live (the model throws, the controller turns the
 * exception into a message) and means the user never loses what they typed.
 *
 * <p>Keyboard: Enter submits from a single-line field, Ctrl+Enter (Cmd+Enter) from
 * anywhere, Escape cancels.
 */
public class FormDialog extends JDialog {

    private final JPanel fields = Page.column();
    private final JLabel error = Page.label(" ", Theme.SMALL, Theme.Weight.REGULAR, Theme.WARN);
    private final JLabel note = Page.label(" ", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_2);
    private final FlatButton primary;
    private final FlatButton cancel = new FlatButton("Cancel", FlatButton.Kind.QUIET);
    private final List<JTextComponent> inputs = new ArrayList<>();
    private JComponent firstInput; // receives the keyboard focus when the dialog opens

    private Supplier<String> submit = () -> null;
    private boolean repeat;
    private int submitted;

    public FormDialog(Component parent, String heading, String primaryLabel) {
        this(parent, heading, primaryLabel, FlatButton.Kind.PRIMARY);
    }

    public FormDialog(Component parent, String heading, String primaryLabel, FlatButton.Kind kind) {
        super(parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent),
                "Sturge", ModalityType.APPLICATION_MODAL);
        primary = new FlatButton(primaryLabel, kind);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.PAPER);
        root.setBorder(BorderFactory.createEmptyBorder(6 * Theme.U, 7 * Theme.U, 5 * Theme.U, 7 * Theme.U));

        JLabel title = Page.label(heading, 16f, Theme.Weight.SEMIBOLD, Theme.INK);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 5 * Theme.U, 0));
        root.add(title, BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);

        JPanel bottom = Page.column();
        error.setBorder(BorderFactory.createEmptyBorder(2 * Theme.U, 0, 0, 0));
        bottom.add(error);
        bottom.add(Box.createVerticalStrut(4 * Theme.U));
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        buttons.add(note);
        buttons.add(Box.createHorizontalGlue());
        buttons.add(cancel);
        buttons.add(Box.createHorizontalStrut(2 * Theme.U));
        buttons.add(primary);
        bottom.add(buttons);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);

        cancel.addActionListener(e -> dispose());
        primary.addActionListener(e -> trySubmit());
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel", this::dispose);
        // A destructive dialog gets no keyboard shortcut to its action: a reflexive Enter
        // must never delete a subject. It has to be clicked.
        if (kind != FlatButton.Kind.DANGER) {
            getRootPane().setDefaultButton(primary); // Enter in a JTextField presses this
            bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,
                    Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "submit", this::trySubmit);
        }
        setResizable(false);
    }

    private void bindKey(KeyStroke key, String name, Runnable action) {
        JComponent c = getRootPane();
        c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        c.getActionMap().put(name, new javax.swing.AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    // ---------------------------------------------------------- building

    public JTextField addField(String label, String value) {
        JTextField f = Fields.textField(value);
        f.setColumns(28);
        addLabelled(label, Fields.frame(f));
        inputs.add(f);
        if (firstInput == null) firstInput = f;
        return f;
    }

    public JTextArea addArea(String label, String value, int rows) {
        JTextArea a = Fields.textArea(value, rows);
        addLabelled(label, Fields.frame(a));
        inputs.add(a);
        if (firstInput == null) firstInput = a;
        return a;
    }

    /** A labelled topic checklist. */
    public TopicPicker addTopicPicker(String label, TopicPicker picker) {
        addLabelled(label, Fields.frame(picker));
        return picker;
    }

    /** For dialogs that only inform (a warning): the primary button is the only one. */
    public void hideCancel() {
        cancel.setVisible(false);
    }

    /** Plain text in the body, for confirmations. */
    public void addMessage(String text) {
        JLabel l = Page.label("<html><div style='width:320px'>" + escape(text) + "</div></html>",
                Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2);
        if (fields.getComponentCount() > 0) fields.add(Box.createVerticalStrut(3 * Theme.U));
        fields.add(l);
    }

    /**
     * A two-column list of rows, such as keyboard shortcuts: a fixed-width left column in ink,
     * the explanation in grey. Pass pairs: {@code "Ctrl+N", "New subject", ...}.
     */
    public void addRows(String... pairs) {
        JPanel grid = new JPanel(new java.awt.GridBagLayout());
        grid.setOpaque(false);
        grid.setAlignmentX(LEFT_ALIGNMENT);
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.insets = new java.awt.Insets(0, 0, 2 * Theme.U, 6 * Theme.U);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            c.gridy = i / 2;
            c.gridx = 0;
            c.weightx = 0;
            grid.add(Page.label(pairs[i], Theme.BODY, Theme.Weight.MEDIUM, Theme.INK), c);
            c.gridx = 1;
            c.weightx = 1;
            grid.add(Page.label(pairs[i + 1], Theme.BODY, Theme.Weight.REGULAR, Theme.INK_2), c);
        }
        if (fields.getComponentCount() > 0) fields.add(Box.createVerticalStrut(3 * Theme.U));
        fields.add(grid);
    }

    /** A labelled combo box, preset to {@code selected} (which may be null for the first item). */
    @SafeVarargs
    public final <T> JComboBox<T> addCombo(String label, T selected, T... items) {
        JComboBox<T> c = Fields.comboBox(items);
        if (selected != null) c.setSelectedItem(selected);
        addLabelled(label, Fields.frame(c));
        if (firstInput == null) firstInput = c;
        return c;
    }

    private void addLabelled(String label, JComponent input) {
        if (fields.getComponentCount() > 0) fields.add(Box.createVerticalStrut(4 * Theme.U));
        JLabel l = Page.label(label, Theme.SMALL, Theme.Weight.MEDIUM, Theme.INK_2);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        fields.add(l);
        fields.add(input);
    }

    /**
     * After a successful submit, clear the fields and stay open instead of closing, so the
     * user can add many cards in a row. The cancel button is relabelled (e.g. "Done").
     */
    public void repeatAfterSubmit(String doneLabel) {
        repeat = true;
        cancel.setText(doneLabel);
    }

    // ----------------------------------------------------------- running

    /**
     * Shows the dialog and blocks until it closes (that is what a modal dialog does).
     *
     * @return how many times {@code submit} succeeded; 0 means the user cancelled
     */
    public int open(Supplier<String> submit) {
        this.submit = submit;
        pack();
        setSize(Math.max(getWidth(), 460), getHeight());
        setLocationRelativeTo(getOwner());
        if (firstInput != null) {
            SwingUtilities.invokeLater(() -> {
                firstInput.requestFocusInWindow();
                if (firstInput instanceof JTextComponent t) t.selectAll();
            });
        }
        setVisible(true); // blocks here until dispose()
        return submitted;
    }

    private void trySubmit() {
        String problem = submit.get();
        if (problem != null) {
            error.setText(problem);
            return;
        }
        submitted++;
        if (!repeat) {
            dispose();
            return;
        }
        error.setText(" ");
        note.setText(submitted + " added");
        inputs.forEach(i -> i.setText(""));
        inputs.get(0).requestFocusInWindow();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Keeps the dialog from shrinking below its content when fields wrap. */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(460, super.getMinimumSize().height);
    }
}
