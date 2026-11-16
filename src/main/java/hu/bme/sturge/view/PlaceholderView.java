package hu.bme.sturge.view;

import javax.swing.Box;
import javax.swing.JPanel;

/** Stands in for a screen that a later build phase delivers. Same scaffold as a real page. */
public class PlaceholderView extends Page {

    public PlaceholderView(String title, String purpose, int phase) {
        super(title);
        setSubtitle(purpose);
        JPanel col = Page.column();
        col.add(Box.createVerticalStrut(2 * Theme.U));
        col.add(Page.label("Built in phase " + phase + ".", Theme.BODY, Theme.Weight.REGULAR, Theme.INK_3));
        setBody(col);
    }
}
