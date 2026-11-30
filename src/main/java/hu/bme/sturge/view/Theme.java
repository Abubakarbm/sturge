package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * The single source of every colour, font and spacing value in the interface.
 *
 * <p>Design rules this class encodes:
 * <ul>
 *   <li>Warm paper tones instead of pure white and grey; near-black ink instead of #000.</li>
 *   <li>One accent colour (a muted green), used only where something needs the eye:
 *       selection, focus, the primary action, data marks.</li>
 *   <li>Structure comes from spacing and thin rules, never from boxes, shadows or gradients.</li>
 *   <li>Two typefaces: Lora (serif) for page titles only, Inter for everything else.
 *       Both are bundled (SIL Open Font Licence), so the app looks the same on every machine.</li>
 * </ul>
 */
public final class Theme {

    private Theme() {
    }

    // ------------------------------------------------------------------ colour

    public static final Color PAPER = new Color(0xFAF9F6);       // content background
    public static final Color SIDEBAR = new Color(0xF2F0EB);     // sidebar background
    public static final Color INK = new Color(0x1D1C1A);         // primary text
    public static final Color INK_2 = new Color(0x6B675F);       // secondary text
    public static final Color INK_3 = new Color(0xA39E94);       // hints, disabled
    public static final Color RULE = new Color(0xE3E0D8);        // hairlines
    public static final Color ACCENT = new Color(0x3E5C4E);      // the one accent
    public static final Color ACCENT_SOFT = new Color(0xE4EAE5); // accent wash for selection
    public static final Color WARN = new Color(0xA8522E);        // close deadlines, conflicts
    public static final Color FIELD = new Color(0xFFFEFC);       // inside text inputs
    public static final Color FIELD_EDGE = new Color(0xD6D2C8);  // input border at rest
    public static final Color HOVER = new Color(0, 0, 0, 10);    // 4 % ink, for hover
    public static final Color PRESSED = new Color(0, 0, 0, 20);

    // ----------------------------------------------------------------- spacing

    /** Every gap in the UI is a multiple of this 4-pixel unit. */
    public static final int U = 4;
    public static final int PAGE_PAD_X = 12 * U;
    public static final int PAGE_PAD_TOP = 10 * U;

    // ------------------------------------------------------------------- fonts

    public enum Weight { REGULAR, MEDIUM, SEMIBOLD }

    private static final Map<Weight, Font> SANS = new EnumMap<>(Weight.class);
    private static Font serif;

    public static Font sans(Weight weight, float size) {
        return SANS.get(weight).deriveFont(size);
    }

    public static Font sans(float size) {
        return sans(Weight.REGULAR, size);
    }

    public static Font serif(float size) {
        return serif.deriveFont(size);
    }

    public static final float BODY = 13f;
    public static final float SMALL = 11.5f;
    public static final float TITLE = 28f;

    // ----------------------------------------------------------------- install

    /** Loads the fonts and configures Swing's defaults. Call once, before any window is built. */
    public static void install() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        UIManager.put("swing.boldMetal", Boolean.FALSE);

        loadFonts();

        try {
            // Metal is the cross-platform look and feel: identical on Windows, macOS and Linux.
            // Everything visible about it is overridden below.
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception e) {
            // Metal ships with every JDK; failing here would be a broken runtime.
            throw new IllegalStateException(e);
        }
        applyDefaults();
    }

    private static void loadFonts() {
        SANS.put(Weight.REGULAR, load("/fonts/Inter-Regular.otf"));
        SANS.put(Weight.MEDIUM, load("/fonts/Inter-Medium.otf"));
        SANS.put(Weight.SEMIBOLD, load("/fonts/Inter-SemiBold.otf"));
        serif = load("/fonts/Lora.ttf");
    }

    private static Font load(String resource) {
        try (InputStream in = Theme.class.getResourceAsStream(resource)) {
            if (in == null) throw new IOException("missing " + resource);
            Font f = Font.createFont(Font.TRUETYPE_FONT, in);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            return f;
        } catch (IOException | FontFormatException e) {
            // Never crash over a font: fall back to the platform sans-serif.
            return new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        }
    }

    private static void applyDefaults() {
        FontUIResource body = new FontUIResource(sans(BODY));
        FontUIResource small = new FontUIResource(sans(SMALL));
        ColorUIResource paper = new ColorUIResource(PAPER);
        ColorUIResource ink = new ColorUIResource(INK);
        ColorUIResource ink3 = new ColorUIResource(INK_3);
        ColorUIResource soft = new ColorUIResource(ACCENT_SOFT);
        ColorUIResource rule = new ColorUIResource(RULE);

        // Every component's font
        for (Object key : UIManager.getLookAndFeelDefaults().keySet().toArray()) {
            if (key.toString().endsWith(".font")) UIManager.put(key, body);
        }
        UIManager.put("MenuItem.acceleratorFont", small);
        UIManager.put("Menu.acceleratorFont", small);

        // Base colours
        for (String c : new String[]{"Panel", "Viewport", "ScrollPane", "OptionPane", "RootPane", "Tree"}) {
            UIManager.put(c + ".background", paper);
        }
        UIManager.put("Label.foreground", ink);
        UIManager.put("Label.disabledForeground", ink3);
        UIManager.put("OptionPane.messageForeground", ink);
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
        UIManager.put("Separator.foreground", rule);
        UIManager.put("Separator.background", paper);

        // Menu bar: flat, one hairline underneath, no Metal gradient
        Border itemPad = BorderFactory.createEmptyBorder(6, 10, 6, 14);
        // Metal reads the gradient from the look-and-feel defaults, so it must be removed there:
        // UIManager.put(key, null) would only clear the user layer and Metal would still find it.
        UIManager.getLookAndFeelDefaults().remove("MenuBar.gradient");
        UIManager.put("MenuBar.background", paper);
        UIManager.put("MenuBar.border", BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, RULE),
                BorderFactory.createEmptyBorder(2, 6, 2, 6)));
        for (String c : new String[]{"Menu", "MenuItem", "CheckBoxMenuItem", "RadioButtonMenuItem"}) {
            UIManager.put(c + ".background", paper);
            UIManager.put(c + ".foreground", ink);
            UIManager.put(c + ".selectionBackground", soft);
            UIManager.put(c + ".selectionForeground", ink);
            UIManager.put(c + ".acceleratorForeground", ink3);
            UIManager.put(c + ".acceleratorSelectionForeground", new ColorUIResource(INK_2));
            UIManager.put(c + ".disabledForeground", ink3);
            UIManager.put(c + ".border", itemPad);
        }
        UIManager.put("Menu.border", BorderFactory.createEmptyBorder(4, 10, 4, 10));
        UIManager.put("PopupMenu.background", paper);
        UIManager.put("PopupMenu.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(RULE), BorderFactory.createEmptyBorder(4, 0, 4, 0)));
        UIManager.put("PopupMenuSeparator.foreground", rule);
        UIManager.put("PopupMenuSeparator.background", paper);

        // Tooltips: ink on paper reversed, no border
        UIManager.put("ToolTip.background", ink);
        UIManager.put("ToolTip.foreground", paper);
        UIManager.put("ToolTip.font", small);
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(5, 8, 5, 8));

        // Scroll bars: thin, no arrow buttons
        UIManager.put("ScrollBarUI", MinimalScrollBarUI.class.getName());

        // Tree: no connecting lines; the sidebar tree paints its own handles and selection
        UIManager.put("Tree.paintLines", Boolean.FALSE);
        UIManager.put("Tree.lineTypeDashed", Boolean.FALSE);
        UIManager.put("Tree.selectionBackground", soft);
        UIManager.put("Tree.selectionForeground", ink);
        UIManager.put("Tree.textBackground", paper);
        UIManager.put("Tree.selectionBorderColor", soft);

        // Text inputs: ink caret, accent-wash selection. Borders come from Fields.frame().
        for (String c : new String[]{"TextField", "TextArea", "FormattedTextField"}) {
            UIManager.put(c + ".background", new ColorUIResource(FIELD));
            UIManager.put(c + ".foreground", ink);
            UIManager.put(c + ".caretForeground", ink);
            UIManager.put(c + ".selectionBackground", soft);
            UIManager.put(c + ".selectionForeground", ink);
            UIManager.put(c + ".inactiveForeground", ink3);
        }

        // Focus rings: the accent, never Metal's blue
        UIManager.put("Button.focus", new ColorUIResource(ACCENT));
        UIManager.put("Focus.color", new ColorUIResource(ACCENT));
    }

    /**
     * A colour {@code t} of the way from {@code a} to {@code b} (0 = a, 1 = b). Charts use it
     * to make shades from the palette, so no chart ever invents a colour of its own.
     */
    public static Color mix(Color a, Color b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k));
    }

    /** Antialiasing for shapes and text; every custom paintComponent starts with this. */
    public static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g2;
    }
}
