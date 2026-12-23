package com.eduludo.View;

import javax.swing.BorderFactory;
import javax.swing.JToggleButton;
import java.awt.Dimension;

/**
 * The day/night switch, shared by every screen so the button looks and behaves the same everywhere.
 * <p>
 * It carries the client property {@code eduLudo.darkModeToggle}, which {@link Theme} looks for when the
 * palette changes: every toggle on screen is then re-selected, re-coloured and re-labelled on its own.
 * That is what keeps the button on one screen in step with {@code Ctrl+D} or with a toggle on another.
 */
public final class ThemeToggle extends JToggleButton {

    private static final long serialVersionUID = 1L;

    public ThemeToggle() {
        putClientProperty("eduLudo.darkModeToggle", Boolean.TRUE);
        setUI(new javax.swing.plaf.basic.BasicToggleButtonUI()); // the Windows one ignores our colours when selected
        setSelected(Theme.isDarkMode());
        setText("Dark mode");
        setIcon(new Theme.ModeIcon());
        setFont(Theme.BODY_BOLD);
        setBackground(Theme.isDarkMode() ? Theme.PRIMARY : Theme.SECONDARY_BUTTON);
        setForeground(Theme.isDarkMode() ? Theme.WHITE : Theme.TEXT);
        setOpaque(true);
        setFocusPainted(false);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(Theme.SPACE_4, Theme.SPACE_8, Theme.SPACE_4, Theme.SPACE_8)));
        setToolTipText("Switch between the day and night appearance (Ctrl+D)");
        getAccessibleContext().setAccessibleName("Dark mode");
        getAccessibleContext().setAccessibleDescription("Dark mode is "
                + (Theme.isDarkMode() ? "on" : "off") + ". Activate to change the theme.");
        addActionListener(event -> Theme.setDarkMode(isSelected()));
        setPreferredSize(new Dimension(132, 44));
    }

    /**
     * A toggle sized for a screen footer, where it sits beside the Back or Close button.
     * The extra right inset keeps it off the summary text that shares the footer: those footers use a
     * {@code BorderLayout} with no gap, so the space has to come from the button itself.
     */
    public static ThemeToggle forFooter() {
        ThemeToggle toggle = new ThemeToggle();
        toggle.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(0, 0, 0, Theme.SPACE_12),
                toggle.getBorder()));
        toggle.setPreferredSize(new Dimension(132 + Theme.SPACE_12, 40));
        return toggle;
    }
}
