package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Graphics;

/**
 * One quiet line at the bottom: library totals on the left, transient messages
 * ("Saved", "Imported 42 cards") on the right. Messages fade back to nothing after
 * four seconds, so feedback never needs a modal dialog.
 */
public class StatusBar extends JPanel {

    private final JLabel left = Page.label("", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_3);
    private final JLabel right = Page.label("", Theme.SMALL, Theme.Weight.REGULAR, Theme.INK_2);
    private final Timer clear = new Timer(4000, e -> right.setText(""));

    public StatusBar() {
        super(new BorderLayout());
        setBackground(Theme.PAPER);
        setBorder(BorderFactory.createEmptyBorder(7, Theme.PAGE_PAD_X, 8, Theme.PAGE_PAD_X));
        add(left, BorderLayout.WEST);
        add(right, BorderLayout.EAST);
        clear.setRepeats(false);
    }

    public void setSummary(String text) {
        left.setText(text);
    }

    public void flash(String message) {
        right.setText(message);
        clear.restart();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(Theme.RULE);
        g.fillRect(0, 0, getWidth(), 1);
    }
}
