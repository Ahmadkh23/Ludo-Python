package com.eduludo.View;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.QuestionLevel;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JEditorPane;
import javax.swing.JToggleButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JScrollBar;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.KeyboardFocusManager;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import java.awt.geom.RoundRectangle2D;

/** Colours and fonts used by every screen, so the whole UI looks consistent. */
public final class Theme {

    // Shared palette follows the current main-menu design.
    public static Color BACKGROUND = new Color(0xEEF2FF);
    public static Color BACKGROUND_END = new Color(0xAABEEA);
    public static Color PANEL = new Color(0xFAFBFF);
    public static Color WHITE = Color.WHITE;
    public static Color TEXT = new Color(0x202E4C);
    public static Color TEXT_ON_LIGHT = new Color(0x2B3D5A);
    public static Color MUTED = new Color(0x566680);
    public static Color PRIMARY = new Color(0x244DB3);
    public static Color PRIMARY_DARK = new Color(0x172440);
    public static Color LOG_ACCENT = new Color(0x3C5C9B);
    public static Color ACCENT_GOLD = new Color(0xFFD36C);
    public static Color SECONDARY_BUTTON = new Color(0xEBF0FC);
    public static Color BRAND_SUBTEXT = new Color(0xC8D6F1);
    public static Color ILLUSTRATION_SHADOW = new Color(0x101A2F);
    public static Color ILLUSTRATION_BOARD = new Color(0xF1F5FF);
    public static Color ILLUSTRATION_TILE = new Color(0xDAE4F4);
    public static Color DIALOG_OVERLAY = new Color(23, 36, 64, 92);
    public static Color QUESTION_TAG_TEXT = new Color(0x293955);
    public static Color SETUP_ALTERNATE = new Color(0xF1F4FB);
    public static Color BRAND_RULE = new Color(0x425475);
    public static Color MENU_RULE = new Color(0xDCE4F5);
    public static Color EXIT_BUTTON = new Color(0xF3F4F8);
    public static Color BRAND_DISC = new Color(0x263A61);
    public static Color BRAND_DISC_LINE = new Color(0x394F7B);
    public static Color ILLUSTRATION_RED = new Color(0xF38C8C);
    public static Color ILLUSTRATION_GREEN = new Color(0x73D6B0);
    public static Color ILLUSTRATION_BLUE = new Color(0x82A9FF);
    public static Color ILLUSTRATION_GREEN_DARK = new Color(0x37795B);
    public static Color ILLUSTRATION_GREEN_LIGHT = new Color(0x83D477);
    public static Color ILLUSTRATION_GREEN_SHADOW = new Color(0x142B33);
    public static Color ILLUSTRATION_GREEN_BELLY = new Color(0xB5E58E);
    public static Color ILLUSTRATION_PINK = new Color(0xFF899E);
    public static Color DANGER = new Color(0xB74738);
    public static Color SUCCESS = new Color(0x347857);
    public static Color BORDER = new Color(0xCBD7EF);
    public static Color BOARD_LINE = new Color(0xB7C5DD);
    public static Color BOARD_BASE = new Color(0x263A61);
    public static Color BOARD_RIM = new Color(0x394F7B);
    public static Color TRACK = new Color(0xF6F8FE);
    public static Color RING = new Color(0xE9EFFB);
    public static Color SAFE = new Color(0xF6E7C4);
    public static Color PROTECTION_STAR = new Color(0xB58427);
    public static Color SURPRISE = new Color(0x596F9D);
    public static Color SURPRISE_MARKER = new Color(0xFFFFFF);
    public static Color FELT = new Color(0x344762);
    public static Color TILE_HIGHLIGHT = new Color(255, 255, 255, 118);
    public static Color ACTIVE_GLOW = new Color(255, 211, 108, 105);
    public static Color SHADOW = new Color(23, 36, 64, 58);
    public static Color PIECE_HIGHLIGHT = new Color(255, 255, 255, 155);
    public static Color PIECE_SPECULAR = new Color(255, 255, 255, 175);
    public static Color PIECE_SHADOW = new Color(23, 36, 64, 72);
    public static Color PROGRESS_TRACK = new Color(0xE7ECF6);
    public static Color DICE_SHADOW = new Color(23, 36, 64, 55);
    public static Color DICE_EDGE = new Color(255, 255, 255, 115);
    public static Color BUTTON_SHADOW = new Color(0, 0, 0, 22);
    public static Color BUTTON_DISABLED_SHADOW = new Color(0, 0, 0, 10);
    public static final double BUTTON_DISABLED_MIX = 0.55;
    public static final double BUTTON_PRESSED_MIX = 0.18;
    public static final double BUTTON_HOVER_MIX = 0.08;
    public static final double BUTTON_FOCUS_MIX = 0.35;
    public static final int RADIUS_SMALL = 10;
    public static final int RADIUS_MEDIUM = 18;
    public static final int RADIUS_LARGE = 22;
    public static final int SPACE_4 = 4;
    public static final int SPACE_8 = 8;
    public static final int SPACE_12 = 12;
    public static final int SPACE_16 = 16;
    public static final int SPACE_24 = 24;
    public static final int BOARD_MARGIN = 8;
    public static final int SIDEBAR_WIDTH = 370;
    public static final int ACTIVE_ACCENT_WIDTH = 5;
    public static final int BUTTON_HEIGHT = 48;
    public static final int PROGRESS_HEIGHT = 6;
    public static final int PLAYER_PROGRESS_HEIGHT = 8;
    public static final int PLAYER_PROGRESS_WIDTH = 92;
    public static final int CASTLE_SHADOW_OPACITY = 125;
    public static final int CASTLE_GLOW_OPACITY = 76;
    public static final int CARD_SHADOW_INSET = 5;
    public static final int CARD_SHADOW_X = 2;
    public static final int CARD_SHADOW_Y = 4;
    public static final int CARD_SHADOW_ALPHA = 28;
    public static final int TILE_HIGHLIGHT_SCALE = 110;
    public static final float TILE_HIGHLIGHT_STROKE = 0.7f;
    public static final int CASTLE_WELL_ALPHA = 125;
    public static final int ACTIVE_GLOW_MIN_ALPHA = 68;
    public static final int HOME_INNER_ALPHA = 165;
    public static final int MOVABLE_GLOW_MIN_ALPHA = 90;
    public static final int MOVABLE_GLOW_RANGE_ALPHA = 120;
    public static final float BOARD_DIM_ALPHA = 0.48f;
    public static final float THIN_STROKE = 0.8f;
    public static final float TILE_RADIUS_SCALE = 0.14f;
    public static final float TILE_INSET_SCALE = 0.018f;
    public static final float TILE_TOP_MIX = 0.18f;
    public static final float SYMBOL_SIZE_SCALE = 0.52f;
    private static final Map<String, BufferedImage> ICONS = new HashMap<>();
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(Theme.class);
    private static final Map<String, Color> LIGHT_COLORS = new HashMap<>();
    private static final Map<String, Color> DARK_COLORS = new HashMap<>();
    private static Map<Color, Color> lastColorTransition = Map.of();
    private static boolean darkMode;
    private static boolean paletteInitialized;

    /** The clear font of Windows, or the standard one of Java where it is missing. */
    private static final String FAMILY = java.util.Arrays.asList(java.awt.GraphicsEnvironment
            .getLocalGraphicsEnvironment().getAvailableFontFamilyNames()).contains("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF;
    public static final Font TITLE = new Font(FAMILY, Font.BOLD, 40);
    public static final Font BRAND_TITLE = new Font(FAMILY, Font.BOLD, 53);
    public static final Font HEADING = new Font(FAMILY, Font.BOLD, 22);
    public static final Font SUBHEADING = new Font(FAMILY, Font.BOLD, 16);
    public static final Font BODY = new Font(FAMILY, Font.PLAIN, 14);
    public static final Font BODY_BOLD = new Font(FAMILY, Font.BOLD, 14);
    public static final Font SMALL = new Font(FAMILY, Font.PLAIN, 12);
    public static final Font MONO = new Font(Font.MONOSPACED, Font.BOLD, 20);
    public static final Font BOARD_SYMBOL = new Font(Font.SANS_SERIF, Font.BOLD, 40);

    static {
        for (java.lang.reflect.Field field : Theme.class.getFields()) {
            if (field.getType() == Color.class && java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                try {
                    LIGHT_COLORS.put(field.getName(), (Color) field.get(null));
                } catch (IllegalAccessException ignored) {
                    // All palette fields are public static values.
                }
            }
        }
        dark("BACKGROUND", 0x101933); dark("BACKGROUND_END", 0x2C4688); dark("PANEL", 0x16223F);
        dark("WHITE", 0xF5F8FF); dark("TEXT", 0xEEF3FF); dark("TEXT_ON_LIGHT", 0x17243A);
        dark("MUTED", 0xA9B8DC); dark("PRIMARY", 0x4C7FE8); dark("PRIMARY_DARK", 0x243B65);
        dark("LOG_ACCENT", 0x79A5FF); dark("ACCENT_GOLD", 0xF5C85D); dark("SECONDARY_BUTTON", 0x2A3B69);
        dark("BRAND_SUBTEXT", 0xCFD9E8); dark("DIALOG_OVERLAY", new Color(4, 8, 15, 160));
        dark("QUESTION_TAG_TEXT", 0x17243A); dark("SETUP_ALTERNATE", 0x1B2849);
        dark("BRAND_RULE", 0x455872); dark("MENU_RULE", 0x35466F); dark("EXIT_BUTTON", 0x2C3C64);
        dark("BRAND_DISC", 0x1B2C42); dark("BOARD_BASE", 0x1B2C42);
        dark("BRAND_DISC_LINE", 0x2A3D55); dark("BOARD_RIM", 0x2A3D55);
        dark("DANGER", 0xF27672); dark("SUCCESS", 0x5BD39A); dark("BORDER", 0x3A4C7C);
        dark("BOARD_LINE", 0x465A73); dark("TRACK", 0x243358); dark("RING", 0x2D3E66);
        dark("SAFE", 0x55472B); dark("PROTECTION_STAR", 0xF2C75C); dark("SURPRISE", 0x4B6387);
        dark("SURPRISE_MARKER", 0xF5F8FF); dark("FELT", 0x22315A);
        dark("TILE_HIGHLIGHT", new Color(255, 255, 255, 38)); dark("ACTIVE_GLOW", new Color(255, 202, 82, 86));
        dark("SHADOW", new Color(0, 0, 0, 100)); dark("PIECE_HIGHLIGHT", new Color(255, 255, 255, 105));
        dark("PIECE_SPECULAR", new Color(255, 255, 255, 205)); dark("PIECE_SHADOW", new Color(0, 0, 0, 105));
        dark("PROGRESS_TRACK", 0x33446F); dark("DICE_SHADOW", new Color(0, 0, 0, 100));
        dark("DICE_EDGE", new Color(255, 255, 255, 85)); dark("BUTTON_SHADOW", new Color(0, 0, 0, 75));
        dark("BUTTON_DISABLED_SHADOW", new Color(0, 0, 0, 38));
    }

    private static void dark(String name, int rgb) {
        DARK_COLORS.put(name, new Color(rgb));
    }

    private static void dark(String name, Color color) {
        DARK_COLORS.put(name, color);
    }

    /**
     * Shows a modal dialog with a soft theme-colored dim over its owner. The owner may be a window, a component
     * inside one, or null (no owner, for example while the game starts): then the dialog is shown without a dim.
     */
    public static void showDimmed(Component owner, javax.swing.JDialog dialog) {
        java.awt.Window window = windowOf(owner);
        if (window instanceof javax.swing.RootPaneContainer root) {
            Component oldGlass = root.getGlassPane();
            JPanel overlay = new JPanel();
            overlay.setOpaque(true);
            overlay.setBackground(DIALOG_OVERLAY);
            root.setGlassPane(overlay);
            overlay.setVisible(true);
            try {
                dialog.setVisible(true);
            } finally {
                overlay.setVisible(false);
                root.setGlassPane(oldGlass);
            }
        } else {
            dialog.setVisible(true);
        }
    }

    /**
     * The window a component belongs to: the component itself if it is a window, its window if it is inside one,
     * otherwise null. ({@code SwingUtilities.getWindowAncestor} alone returns null for a window and fails for null.)
     */
    public static java.awt.Window windowOf(Component component) {
        if (component == null) {
            return null;
        }
        return component instanceof java.awt.Window w ? w : javax.swing.SwingUtilities.getWindowAncestor(component);
    }

    private Theme() {
    }

    /** The box of a check box in the colours of the theme. */
    private static final class CheckIcon implements javax.swing.Icon, javax.swing.plaf.UIResource {
        @Override public int getIconWidth() { return 20; }
        @Override public int getIconHeight() { return 18; }
        @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
            javax.swing.ButtonModel model = ((javax.swing.AbstractButton) component).getModel();
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color on = model.isEnabled() ? PRIMARY : BORDER;
            g.setColor(model.isSelected() ? on : model.isRollover() ? SECONDARY_BUTTON : PANEL);
            g.fillRoundRect(x + 1, y + 1, 16, 16, 6, 6);
            g.setColor(model.isSelected() ? on : model.isEnabled() ? MUTED : BORDER);
            g.setStroke(new java.awt.BasicStroke(1.5f));
            g.drawRoundRect(x + 1, y + 1, 16, 16, 6, 6);
            if (model.isSelected()) {
                g.setColor(readableText(on, WHITE));
                g.setStroke(new java.awt.BasicStroke(2.4f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                g.drawPolyline(new int[] {x + 5, x + 8, x + 13}, new int[] {y + 9, y + 12, y + 6}, 3);
            }
            g.dispose();
        }
    }

    /** The rounded surface of the small switches (sound, day and night). */
    static void paintSwitch(Graphics graphics, Component button, int width) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color fill = button.getBackground();
        if (button instanceof javax.swing.AbstractButton b && b.getModel().isRollover()) {
            fill = mix(fill, darkMode ? WHITE : PRIMARY_DARK, 0.08);
        }
        g.setColor(mix(fill, Color.BLACK, 0.26));
        g.fillRoundRect(0, 4, width - 1, button.getHeight() - 4, RADIUS_MEDIUM, RADIUS_MEDIUM);
        g.setColor(fill);
        g.fillRoundRect(0, 0, width - 1, button.getHeight() - 5, RADIUS_MEDIUM, RADIUS_MEDIUM);
        g.dispose();
    }

    /** Small vector crescent for the theme toggle; it inherits the active control colors. */
    public static final class ModeIcon implements javax.swing.Icon {
        @Override public int getIconWidth() { return 18; }
        @Override public int getIconHeight() { return 18; }
        @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(component.getForeground());
            g.fillOval(x + 2, y + 2, 14, 14);
            g.setColor(component.getBackground());
            g.fillOval(x + 7, y, 12, 12);
            g.dispose();
        }
    }

    /** Applies the saved palette to the whole application, including already-open dialogs. */
    public static void installSwingDefaults() {
        if (!paletteInitialized) {
            applyPalette(PREFERENCES.getBoolean("darkMode", false));
            paletteInitialized = true;
        }
        installDefaults();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(event -> {
            if (event.getID() == KeyEvent.KEY_PRESSED && event.getKeyCode() == KeyEvent.VK_D
                    && (event.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0) {
                setDarkMode(!darkMode);
                return true;
            }
            if (event.getID() == KeyEvent.KEY_PRESSED && event.getKeyCode() == KeyEvent.VK_M
                    && (event.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0) {
                Sounds.setMuted(!Sounds.isMuted());
                for (Window window : Window.getWindows()) window.repaint();
                return true;
            }
            return false;
        });
    }

    private static void installDefaults() {
        UIManager.put("Panel.background", PANEL);
        UIManager.put("Viewport.background", PANEL);
        UIManager.put("ScrollPane.background", PANEL);
        UIManager.put("TextArea.background", PANEL);
        UIManager.put("TextArea.foreground", TEXT);
        UIManager.put("TextField.background", PANEL);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("PasswordField.background", PANEL);
        UIManager.put("PasswordField.foreground", TEXT);
        UIManager.put("Table.background", PANEL);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.selectionBackground", SECONDARY_BUTTON);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("TableHeader.background", PRIMARY);
        UIManager.put("TableHeader.foreground", WHITE);
        UIManager.put("ComboBox.background", PANEL);
        UIManager.put("ComboBox.foreground", TEXT);
        // The Windows drop-down ignores the background colour, which gave white text on white in dark mode.
        UIManager.put("ComboBoxUI", FlatComboBoxUI.class.getName());
        UIManager.put(FlatComboBoxUI.class.getName(), FlatComboBoxUI.class);
        UIManager.put("ScrollBarUI", FlatScrollBarUI.class.getName());
        UIManager.put(FlatScrollBarUI.class.getName(), FlatScrollBarUI.class);
        UIManager.put("CheckBox.icon", new CheckIcon());
        UIManager.put("ComboBox.font", BODY);
        UIManager.put("ComboBox.border", BorderFactory.createLineBorder(BORDER));
        UIManager.put("ComboBox.buttonBackground", SECONDARY_BUTTON);
        UIManager.put("ComboBox.buttonDarkShadow", TEXT);
        UIManager.put("ComboBox.selectionBackground", SECONDARY_BUTTON);
        UIManager.put("ComboBox.selectionForeground", TEXT);
        UIManager.put("ComboBox.disabledBackground", PANEL);
        UIManager.put("ComboBox.disabledForeground", MUTED);
        UIManager.put("List.background", PANEL);
        UIManager.put("List.foreground", TEXT);
        UIManager.put("OptionPane.background", PANEL);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("OptionPane.messageFont", BODY);
        UIManager.put("Button.background", SECONDARY_BUTTON);
        UIManager.put("Button.foreground", TEXT);
        UIManager.put("Button.font", BODY_BOLD);
        UIManager.put("OptionPane.errorIcon", null);
        UIManager.put("OptionPane.informationIcon", null);
        UIManager.put("OptionPane.questionIcon", null);
        UIManager.put("OptionPane.warningIcon", null);
        UIManager.put("ToolTip.background", PANEL);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER));
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    /** Changes only visual state; the game model, clock, turn and open dialog state are not reset. */
    public static void setDarkMode(boolean enabled) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setDarkMode(enabled));
            return;
        }
        if (!paletteInitialized || darkMode != enabled) {
            applyPalette(enabled);
            paletteInitialized = true;
        }
        PREFERENCES.putBoolean("darkMode", enabled);
        installDefaults();
        for (Window window : Window.getWindows()) {
            applyComponentTheme(window);
            window.invalidate();
            window.validate();
            window.repaint();
        }
    }

    private static void applyPalette(boolean dark) {
        boolean wasDark = darkMode;
        Map<Color, Color> transition = new HashMap<>();
        try {
            for (java.lang.reflect.Field field : Theme.class.getFields()) {
                if (field.getType() != Color.class || !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                Color oldColor = (Color) field.get(null);
                Color newColor = dark ? DARK_COLORS.getOrDefault(field.getName(), LIGHT_COLORS.get(field.getName()))
                        : LIGHT_COLORS.get(field.getName());
                if (oldColor != null && newColor != null) {
                    transition.put(oldColor, newColor);
                    field.set(null, newColor);
                }
            }
        } catch (IllegalAccessException ignored) {
            // All public palette fields can be updated here.
        }
        for (PlayerColor c : PlayerColor.values()) {
            transition.put(playerColor(c, false, wasDark), playerColor(c, false, dark));
            transition.put(playerColor(c, true, wasDark), playerColor(c, true, dark));
            if (wasDark) transition.put(playerAccent(c, true), playerAccent(c, false));
        }
        for (QuestionLevel level : QuestionLevel.values()) {
            transition.put(questionColor(level, wasDark), questionColor(level, dark));
            transition.put(questionText(level, wasDark), questionText(level, dark));
        }
        lastColorTransition = transition;
        darkMode = dark;
    }

    static Color remapColor(Color color) {
        return color == null ? null : lastColorTransition.getOrDefault(color, color);
    }

    private static void applyComponentTheme(Component component) {
        if (component instanceof JComponent jc) {
            Color background = remapColor(jc.getBackground());
            Color foreground = remapColor(jc.getForeground());
            if (background != null) jc.setBackground(background);
            if (foreground != null) jc.setForeground(foreground);
            Border border = remapBorder(jc.getBorder());
            if (border != jc.getBorder()) jc.setBorder(border);
            if (jc instanceof CardPanel card) card.refreshPalette();
            if (jc instanceof RoundButton button) button.refreshPalette();
            if (jc instanceof JTable table) {
                table.setSelectionBackground(SECONDARY_BUTTON);
                table.setSelectionForeground(TEXT);
                table.setGridColor(BORDER);
                table.getTableHeader().setBackground(PRIMARY);
                table.getTableHeader().setForeground(readableText(PRIMARY, WHITE));
            }
            if (jc instanceof JScrollBar bar) {
                bar.setBackground(PANEL);
                bar.setForeground(BORDER);
            }
            if (Boolean.TRUE.equals(jc.getClientProperty("eduLudo.darkModeToggle"))
                    && jc instanceof JToggleButton toggle) {
                toggle.setSelected(darkMode);
                if (!toggle.getText().isEmpty()) { // the icon-only toggle of the game screen stays icon-only
                    toggle.setText("Dark mode");
                }
                toggle.setIcon(new ModeIcon());
                toggle.setBackground(darkMode ? PRIMARY : SECONDARY_BUTTON);
                toggle.setForeground(darkMode ? WHITE : TEXT);
                toggle.getAccessibleContext().setAccessibleDescription("Dark mode is "
                        + (darkMode ? "on" : "off") + ". Activate to change the theme.");
            }
            Object playerAccent = jc.getClientProperty("eduLudo.playerAccent");
            if (playerAccent instanceof PlayerColor color) jc.setForeground(Theme.playerAccent(color));
            Object playerRow = jc.getClientProperty("eduLudo.playerRow");
            if (playerRow instanceof PlayerColor color) jc.setBackground(Theme.playerRow(color));
            if (jc instanceof JEditorPane editor && Boolean.TRUE.equals(jc.getClientProperty("eduLudo.rulesHtml"))) {
                int caret = editor.getCaretPosition();
                editor.setText(Dialogs.rulesHtml());
                editor.setCaretPosition(Math.min(caret, editor.getDocument().getLength()));
            }
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) applyComponentTheme(child);
        }
        if (component instanceof GamePanel gamePanel) gamePanel.refreshTheme();
        if (component instanceof JComponent jc) jc.repaint();
    }

    private static Border remapBorder(Border border) {
        if (border instanceof LineBorder line) {
            Color mapped = remapColor(line.getLineColor());
            return mapped == line.getLineColor() ? border
                    : BorderFactory.createLineBorder(mapped, line.getThickness(), line.getRoundedCorners());
        }
        if (border instanceof MatteBorder matte && matte.getMatteColor() != null) {
            Color mapped = remapColor(matte.getMatteColor());
            if (mapped != matte.getMatteColor()) {
                java.awt.Insets insets = matte.getBorderInsets();
                return BorderFactory.createMatteBorder(insets.top, insets.left, insets.bottom, insets.right, mapped);
            }
        }
        if (border instanceof CompoundBorder compound) {
            Border outside = remapBorder(compound.getOutsideBorder());
            Border inside = remapBorder(compound.getInsideBorder());
            if (outside != compound.getOutsideBorder() || inside != compound.getInsideBorder()) {
                return BorderFactory.createCompoundBorder(outside, inside);
            }
        }
        return border;
    }

    public static void paintTabletop(Graphics2D g, Component component) {
        g.setPaint(new GradientPaint(0, 0, BACKGROUND,
                component.getWidth(), component.getHeight(), BACKGROUND_END));
        g.fillRect(0, 0, component.getWidth(), component.getHeight());
    }

    private static Color playerColor(PlayerColor c, boolean light, boolean darkPalette) {
        return switch (c) {
            case RED -> new Color(darkPalette ? (light ? 0x59303B : 0x7C3547) : (light ? 0xFAD4D9 : 0xEF6877));
            case GREEN -> new Color(darkPalette ? (light ? 0x244A43 : 0x176C54) : (light ? 0xC8EBDD : 0x27A77F));
            case YELLOW -> new Color(darkPalette ? (light ? 0x594A2B : 0x8D6A1E) : (light ? 0xF7E9C5 : 0xDDAA28));
            case BLUE -> new Color(darkPalette ? (light ? 0x2E456B : 0x345AA8) : (light ? 0xD5E0FA : 0x527DE0));
        };
    }

    private static Color questionColor(QuestionLevel level, boolean darkPalette) {
        return switch (level) {
            case EASY -> new Color(darkPalette ? 0x68D391 : 0x2D8658);
            case MEDIUM -> new Color(darkPalette ? 0xFFD84D : 0xF7CB2D); // yellow, as the assignment asks
            case HARD -> new Color(darkPalette ? 0xFF7A82 : 0xB73840);
        };
    }

    /** The question colour for writing on a panel: yellow is too pale to read on white. */
    private static Color questionText(QuestionLevel level, boolean darkPalette) {
        return level == QuestionLevel.MEDIUM && !darkPalette ? new Color(0x7A5B00) : questionColor(level, darkPalette);
    }

    public static Color textColor(QuestionLevel level) { return questionText(level, darkMode); }

    public static Color color(PlayerColor c) { return playerColor(c, false, darkMode); }
    public static Color light(PlayerColor c) { return playerColor(c, true, darkMode); }
    public static Color dark(PlayerColor c) { return mix(color(c), Color.BLACK, darkMode ? 0.24 : 0.28); }
    /** High contrast version for small markers, progress fills and bright pawn faces. */
    private static Color playerAccent(PlayerColor c, boolean darkPalette) {
        if (!darkPalette) return playerColor(c, false, false);
        return switch (c) {
            case RED -> new Color(0xFF8190);
            case GREEN -> new Color(0x54D8B0);
            case YELLOW -> new Color(0xFFD36C);
            case BLUE -> new Color(0x8DB1FF);
        };
    }
    public static Color playerAccent(PlayerColor c) { return playerAccent(c, darkMode); }
    public static Color ownerSymbol(PlayerColor c) { return darkMode ? playerAccent(c) : dark(c); }
    public static Color playerRow(PlayerColor c) { return darkMode ? mix(PANEL, color(c), 0.20) : light(c); }

    /** A lighter in-hue highlight for the board's center pinwheel. */
    public static Color pinwheelLight(PlayerColor c) {
        return mix(color(c), WHITE, 0.38);
    }

    /** Chooses readable foreground text for a filled color, using relative luminance. */
    public static Color contrastText(Color background) {
        return luminance(background) > 0.179 ? (darkMode ? TEXT_ON_LIGHT : TEXT) : WHITE;
    }

    public static Color readableText(Color background, Color preferred) {
        return contrastRatio(background, preferred) >= 4.5 ? preferred : contrastText(background);
    }

    private static double contrastRatio(Color a, Color b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(Color color) {
        double r = linear(color.getRed() / 255.0);
        double g = linear(color.getGreen() / 255.0);
        double b = linear(color.getBlue() / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    public static Color color(QuestionLevel level) {
        return questionColor(level, darkMode);
    }

    /** Mixes two colours: amount 0 = a, 1 = b. */
    public static Color mix(Color a, Color b, double amount) {
        double k = 1 - amount;
        return new Color(
                (int) Math.round(a.getRed() * k + b.getRed() * amount),
                (int) Math.round(a.getGreen() * k + b.getGreen() * amount),
                (int) Math.round(a.getBlue() * k + b.getBlue() * amount));
    }

    public static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    public static JLabel centered(String text, Font font, Color color) {
        JLabel l = label(text, font, color);
        l.setHorizontalAlignment(SwingConstants.CENTER);
        return l;
    }

    public static ImageIcon assetIcon(String name) {
        return assetIcon(name, 24);
    }

    public static ImageIcon assetIcon(String name, int size) {
        BufferedImage source = loadIcon(name);
        Image image = source.getScaledInstance(size, size, Image.SCALE_SMOOTH);
        return new ImageIcon(image);
    }

    public static ImageIcon assetIcon(String name, int size, Color tint) {
        BufferedImage source = loadIcon(name);
        BufferedImage colored = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int alpha = source.getRGB(x, y) >>> 24;
                colored.setRGB(x, y, (alpha << 24) | (tint.getRGB() & 0x00FFFFFF));
            }
        }
        return new ImageIcon(colored.getScaledInstance(size, size, Image.SCALE_SMOOTH));
    }

    private static BufferedImage loadIcon(String name) {
        BufferedImage existing = ICONS.get(name);
        if (existing != null) {
            return existing;
        }
        URL resource = Theme.class.getResource("/com/eduludo/assets/icons/" + name + ".png");
        if (resource == null) {
            throw new IllegalStateException("Missing visual asset: " + name);
        }
        try {
            BufferedImage image = javax.imageio.ImageIO.read(resource);
            ICONS.put(name, image);
            return image;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load visual asset: " + name, e);
        }
    }

    public static Border card() {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER, 1, true),
                BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    /** A rounded, softly shadowed surface for game-side cards and dialogs. */
    @SuppressWarnings("this-escape")
    public static class CardPanel extends JPanel {
        private static final long serialVersionUID = 1L;
        private Color surface;

        public CardPanel(LayoutManager layout) {
            this(layout, PANEL);
        }

        public CardPanel(LayoutManager layout, Color surface) {
            super(layout);
            this.surface = surface;
            setOpaque(false);
        }

        void refreshPalette() {
            surface = remapColor(surface);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double inset = CARD_SHADOW_INSET;
            RoundRectangle2D card = new RoundRectangle2D.Double(inset, inset,
                    Math.max(0, getWidth() - inset * 2 - 1), Math.max(0, getHeight() - inset * 2 - 1),
                    RADIUS_LARGE, RADIUS_LARGE);
            g.setColor(withAlpha(SHADOW, CARD_SHADOW_ALPHA));
            g.fill(new RoundRectangle2D.Double(inset + CARD_SHADOW_X, inset + CARD_SHADOW_Y, card.getWidth(), card.getHeight(),
                    RADIUS_LARGE, RADIUS_LARGE));
            g.setColor(surface);
            g.fill(card);
            g.setColor(BORDER);
            g.draw(card);
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    public static <T extends JComponent> T padded(T c, int top, int left, int bottom, int right) {
        c.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
        return c;
    }
}

