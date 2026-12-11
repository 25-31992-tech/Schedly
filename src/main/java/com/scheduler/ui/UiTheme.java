package com.scheduler.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

public final class UiTheme {
    public static final String APP_NAME = "Schedly.";
    public static final String TAGLINE = "SMART SCHEDULE";
    public static final Color ORANGE = new Color(0xFF6B00);
    public static final Color ORANGE_DARK = new Color(0xE05E00);
    public static final Color ORANGE_LIGHT = new Color(0xFFE3CF);  // selected table row
    public static final Color CREAM = new Color(0xFDF9F6);         // page background
    public static final Color SAND = new Color(0xF4F1ED);          // sidebar, cards, table cells
    public static final Color LINE = new Color(0xE6E2DD);          // borders and grid lines
    public static final Color TEXT = new Color(0x111111);
    public static final Color ERROR_RED = new Color(0xB3173A);
    public static final Color OK_GREEN = new Color(0x2E7D32);
    public static final Color MUTED = new Color(0x6B6B6B);
    public static final Color PRIMARY = ORANGE;
    public static final Color SIDEBAR_BG = SAND;
    public static final Color BORDER = LINE;

    // ---------- Fonts ----------
    public enum Weight { LIGHT, REGULAR, MEDIUM, SEMIBOLD, BOLD }

    private static final Map<Weight, Font> FONTS = new EnumMap<>(Weight.class);

    private UiTheme() { }


    public static void install() {
        loadFonts();
        if (FONTS.containsKey(Weight.REGULAR)) {
            FlatLaf.setPreferredFontFamily("Poppins");
            FlatLaf.setPreferredLightFontFamily("Poppins Light");
            FlatLaf.setPreferredSemiboldFontFamily("Poppins SemiBold");
        }
        FlatLightLaf.setup();

        // rounded corners like the design
        UIManager.put("Button.arc", 16);
        UIManager.put("Component.arc", 14);
        UIManager.put("TextComponent.arc", 14);
        UIManager.put("CheckBox.arc", 6);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 10);

        // backgrounds
        UIManager.put("Panel.background", CREAM);
        UIManager.put("OptionPane.background", CREAM);
        UIManager.put("Viewport.background", SAND);
        UIManager.put("TabbedPane.background", SAND);
        UIManager.put("CheckBox.background", CREAM);

        // inputs: white, thin warm border, orange when focused
        UIManager.put("TextField.background", Color.WHITE);
        UIManager.put("PasswordField.background", Color.WHITE);
        UIManager.put("FormattedTextField.background", Color.WHITE);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("Component.borderColor", LINE);
        UIManager.put("Component.focusedBorderColor", ORANGE);
        UIManager.put("Component.focusColor", ORANGE_LIGHT);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("ComboBox.selectionBackground", ORANGE);
        UIManager.put("List.selectionBackground", ORANGE);
        UIManager.put("CheckBox.icon.selectedBackground", ORANGE);
        UIManager.put("CheckBox.icon.selectedBorderColor", ORANGE);
        UIManager.put("CheckBox.icon.checkmarkColor", Color.WHITE);
        UIManager.put("CheckBox.icon.focusedBorderColor", ORANGE);

        // buttons: light grey with bold black text (primary ones are made orange below)
        UIManager.put("Button.background", SAND);
        UIManager.put("Button.foreground", TEXT);
        UIManager.put("Button.borderColor", LINE);
        UIManager.put("Button.hoverBackground", new Color(0xEDE8E2));
        UIManager.put("Button.pressedBackground", new Color(0xE3DDD6));
        UIManager.put("Button.focusedBorderColor", ORANGE);
        UIManager.put("Button.font", font(Weight.SEMIBOLD, 14f));
        UIManager.put("Button.margin", new java.awt.Insets(6, 18, 6, 18));

        // tables: sand cells, warm grid lines, bold header, light orange selection
        UIManager.put("Table.background", SAND);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.gridColor", LINE);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", true);
        UIManager.put("Table.intercellSpacing", new java.awt.Dimension(1, 1));
        UIManager.put("Table.selectionBackground", ORANGE_LIGHT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.selectionInactiveBackground", ORANGE_LIGHT);
        UIManager.put("Table.selectionInactiveForeground", TEXT);
        UIManager.put("Table.font", font(Weight.LIGHT, 14f));
        UIManager.put("TableHeader.background", SAND);
        UIManager.put("TableHeader.foreground", TEXT);
        UIManager.put("TableHeader.separatorColor", LINE);
        UIManager.put("TableHeader.bottomSeparatorColor", LINE);
        UIManager.put("TableHeader.height", 44);
        UIManager.put("TableHeader.font", font(Weight.BOLD, 14f));
        UIManager.put("ScrollPane.background", SAND);

        // tabs (Teachers | Students): flat, orange underline
        UIManager.put("TabbedPane.underlineColor", ORANGE);
        UIManager.put("TabbedPane.inactiveUnderlineColor", ORANGE);
        UIManager.put("TabbedPane.tabSelectionHeight", 3);
        UIManager.put("TabbedPane.selectedBackground", SAND);
        UIManager.put("TabbedPane.hoverColor", new Color(0xEDE8E2));
        UIManager.put("TabbedPane.tabHeight", 40);
        UIManager.put("TabbedPane.font", font(Weight.REGULAR, 15f));
    }

    /** Loads Poppins from the classpath (src/main/resources/fonts) or, failing that, from the project folder. */
    private static void loadFonts() {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (Weight w : Weight.values()) {
            String file = "Poppins-" + switch (w) {
                case LIGHT -> "Light";
                case REGULAR -> "Regular";
                case MEDIUM -> "Medium";
                case SEMIBOLD -> "SemiBold";
                case BOLD -> "Bold";
            } + ".ttf";
            try (InputStream in = openFont(file)) {
                if (in != null) {
                    Font f = Font.createFont(Font.TRUETYPE_FONT, in);
                    ge.registerFont(f);
                    FONTS.put(w, f);
                }
            } catch (Exception e) {
                // font missing or broken: the app still works with the default font
            }
        }
    }

    private static InputStream openFont(String file) throws java.io.IOException {
        InputStream in = UiTheme.class.getResourceAsStream("/fonts/" + file);
        if (in != null) {
            return in;
        }
        for (String dir : new String[] {"src/main/resources/fonts", "resources/fonts", "fonts"}) {
            Path p = Paths.get(dir, file);
            if (Files.isRegularFile(p)) {
                return Files.newInputStream(p);
            }
        }
        return null;
    }

    /** Poppins in the given weight and size (falls back to the normal font if Poppins is missing). */
    public static Font font(Weight weight, float size) {
        Font f = FONTS.get(weight);
        if (f != null) {
            return f.deriveFont(Font.PLAIN, size);
        }
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        }
        int style = weight == Weight.BOLD || weight == Weight.SEMIBOLD ? Font.BOLD : Font.PLAIN;
        return base.deriveFont(style, size);
    }

    // ---------- Buttons ----------

    /** Orange button with white bold text (Save, Add, Generate, Log in...). */
    public static JButton primary(JButton b) {
        b.setBackground(ORANGE);
        b.setForeground(Color.WHITE);
        b.setFont(font(Weight.BOLD, 14f));
        b.putClientProperty("FlatLaf.style", "background: #FF6B00; foreground: #FFFFFF; borderColor: #FF6B00;"
                + "hoverBackground: #F26500; pressedBackground: #E05E00; focusedBackground: #FF6B00;"
                + "focusedBorderColor: #C95400;"
                + "default.background: #FF6B00; default.foreground: #FFFFFF; default.borderColor: #FF6B00;"
                + "default.hoverBackground: #F26500; default.pressedBackground: #E05E00;"
                + "default.focusedBackground: #FF6B00; default.focusedBorderColor: #C95400");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Light grey button with bold black text (Clear, Import CSV, Export CSV...). */
    public static JButton secondary(JButton b) {
        b.setFont(font(Weight.BOLD, 14f));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** White button with red bold text (Delete). */
    public static JButton danger(JButton b) {
        b.setBackground(Color.WHITE);
        b.setForeground(ERROR_RED);
        b.setFont(font(Weight.BOLD, 14f));
        b.putClientProperty("FlatLaf.style", "background: #FFFFFF; foreground: #B3173A; hoverBackground: #FDF0F2");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Underlined text that acts like a link (Log out). */
    public static JButton link(JButton b) {
        b.setText("<html><u>" + b.getText() + "</u></html>");
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** The big grey search box of the design. */
    public static JTextField searchField(JTextField f) {
        f.setBackground(SAND);
        f.setFont(font(Weight.LIGHT, 15f));
        f.putClientProperty("FlatLaf.style", "background: #F4F1ED; margin: 8,14,8,14");
        f.putClientProperty("JTextField.placeholderText", "Type to filter...");
        return f;
    }

    /** Small grey label above an input ("Search", "Date"...). */
    public static JLabel fieldLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Weight.REGULAR, 13f));
        l.setForeground(new Color(0x333333));
        return l;
    }

    /** The grey line under a table ("3 rooms · Click a row to edit it."). */
    public static JLabel footnote(JLabel l) {
        l.setFont(font(Weight.REGULAR, 13f));
        l.setForeground(TEXT);
        l.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 0));
        return l;
    }

    /** Gives a component the page background (used for wrapper panels). */
    public static <T extends JComponent> T cream(T c) {
        c.setBackground(CREAM);
        return c;
    }

    // ---------- Toolbars ----------

    /** An input with a small label above it ("Search", "Date"...). A blank label means no label. */
    public static final class Labeled extends javax.swing.JPanel {
        private static final long serialVersionUID = 1L;
        private final String label;
        private final JComponent input;

        public Labeled(String label, JComponent input) {
            super(new java.awt.BorderLayout(0, 6));
            this.label = label == null ? "" : label.trim();
            this.input = input;
            add(fieldLabel(this.label.isEmpty() ? " " : this.label), java.awt.BorderLayout.NORTH);
            add(input, java.awt.BorderLayout.CENTER);
        }
    }

    /**
     * One toolbar row: small labels on top, and every control CENTERED on one line under them
     * (a checkbox or a date picker sits in the middle of the row, not at the top).
     * left = from the left edge, right = pushed to the right edge.
     */
    public static javax.swing.JPanel toolbar(java.util.List<? extends JComponent> left,
            java.util.List<? extends JComponent> right) {
        javax.swing.JPanel bar = new javax.swing.JPanel(new java.awt.GridBagLayout());
        bar.setOpaque(false);
        int col = 0;
        for (JComponent c : left) {
            col = addToToolbar(bar, c, col);
        }
        java.awt.GridBagConstraints fill = new java.awt.GridBagConstraints();
        fill.gridx = col++;
        fill.gridy = 1;
        fill.weightx = 1;
        bar.add(javax.swing.Box.createHorizontalStrut(0), fill);
        for (JComponent c : right) {
            col = addToToolbar(bar, c, col);
        }
        return bar;
    }

    private static int addToToolbar(javax.swing.JPanel bar, JComponent c, int col) {
        String label = "";
        JComponent input = c;
        if (c instanceof Labeled l) {
            label = l.label;
            input = l.input;
        }
        java.awt.GridBagConstraints top = new java.awt.GridBagConstraints();
        top.gridx = col;
        top.gridy = 0;
        top.anchor = java.awt.GridBagConstraints.SOUTHWEST;
        top.insets = new java.awt.Insets(0, col == 0 ? 0 : 14, 6, 0);
        bar.add(fieldLabel(label.isEmpty() ? " " : label), top);
        java.awt.GridBagConstraints mid = new java.awt.GridBagConstraints();
        mid.gridx = col;
        mid.gridy = 1;
        mid.anchor = java.awt.GridBagConstraints.WEST; // = vertically centered in the row
        mid.insets = new java.awt.Insets(0, col == 0 ? 0 : 14, 0, 0);
        // never squash a control: when the row is too narrow, only the search box gets smaller
        java.awt.Dimension pref = input.getPreferredSize();
        input.setMinimumSize(input instanceof JTextField ? new java.awt.Dimension(Math.min(pref.width, 200), pref.height) : pref);
        bar.add(input, mid);
        return col + 1;
    }
}
