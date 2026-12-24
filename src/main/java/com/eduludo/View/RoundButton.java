package com.eduludo.View;

import javax.swing.JButton;
import javax.swing.Icon;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** A flat, rounded button that looks the same on Windows, macOS and Linux. */
public final class RoundButton extends JButton {

    private static final long serialVersionUID = 1L;

    private Color base;
    private Color textColor;
    private String themeIcon;
    private int themeIconSize;

    public RoundButton(String text, Color base) {
        this(text, base, Theme.WHITE);
    }

    public RoundButton(String text, Color base, Color textColor) {
        super(text);
        this.base = base;
        this.textColor = textColor;
        setFont(Theme.BODY_BOLD);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static RoundButton primary(String text) {
        return new RoundButton(text, Theme.PRIMARY);
    }

    public static RoundButton secondary(String text) {
        return new RoundButton(text, Theme.SECONDARY_BUTTON, Theme.TEXT);
    }

    public static RoundButton danger(String text) {
        return new RoundButton(text, Theme.DANGER);
    }

    public void setBase(Color base) {
        this.base = base;
        repaint();
    }

    public void setTextColor(Color textColor) {
        this.textColor = textColor;
        repaint();
    }

    void refreshPalette() {
        base = Theme.remapColor(base);
        textColor = Theme.remapColor(textColor);
        setForeground(Theme.remapColor(getForeground()));
        if (themeIcon != null) setIcon(Theme.assetIcon(themeIcon, themeIconSize, Theme.readableText(base, textColor)));
        repaint();
    }

    public void setThemeIcon(String name, int size) {
        themeIcon = name;
        themeIconSize = size;
        setIcon(Theme.assetIcon(name, size, Theme.readableText(base, textColor)));
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        Icon icon = getIcon();
        int iconWidth = icon == null ? 0 : icon.getIconWidth() + 10;
        int iconHeight = icon == null ? 0 : icon.getIconHeight() + 12;
        return new Dimension(Math.max(110, fm.stringWidth(getText()) + 36 + iconWidth),
                Math.max(40, Math.max(fm.getHeight() + 18, iconHeight)));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color fill = base;
        if (!isEnabled()) {
            fill = Theme.mix(base, Theme.isDarkMode() ? Theme.PANEL : Theme.WHITE, Theme.BUTTON_DISABLED_MIX);
        } else if (getModel().isPressed()) {
            fill = Theme.mix(base, Theme.PRIMARY_DARK, Theme.BUTTON_PRESSED_MIX);
        } else if (getModel().isRollover()) {
            fill = Theme.mix(base, Theme.PRIMARY_DARK, Theme.BUTTON_HOVER_MIX);
        }
        // a thick key: it goes down when it is pressed
        int down = isEnabled() && getModel().isPressed() ? 3 : 0;
        g2.setColor(Theme.mix(fill, Color.BLACK, isEnabled() ? 0.26 : 0.12));
        g2.fillRoundRect(0, 4, getWidth() - 1, getHeight() - 4, Theme.RADIUS_MEDIUM, Theme.RADIUS_MEDIUM);
        g2.setColor(fill);
        g2.fillRoundRect(0, down, getWidth() - 1, getHeight() - 5, Theme.RADIUS_MEDIUM, Theme.RADIUS_MEDIUM);
        g2.translate(0, down);
        if (isFocusOwner()) {
            g2.setColor(Theme.mix(fill, Theme.PRIMARY_DARK, Theme.BUTTON_FOCUS_MIX));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 7, Theme.RADIUS_SMALL, Theme.RADIUS_SMALL);
        }
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        Color text = Theme.readableText(fill, textColor);
        g2.setColor(isEnabled() ? text : Theme.mix(text, fill, 0.35));
        Icon icon = getIcon();
        int iconWidth = icon == null ? 0 : icon.getIconWidth();
        int gap = icon == null ? 0 : 10;
        int contentWidth = iconWidth + gap + fm.stringWidth(getText());
        int x = (getWidth() - contentWidth) / 2;
        if (icon != null) {
            icon.paintIcon(this, g2, x, (getHeight() - icon.getIconHeight()) / 2 - 2);
            x += iconWidth + gap;
        }
        int y = (getHeight() - 5 - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), x, y);
        g2.dispose();
    }
}

