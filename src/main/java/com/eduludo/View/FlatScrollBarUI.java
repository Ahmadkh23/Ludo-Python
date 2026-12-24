package com.eduludo.View;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** A thin scroll bar in the colours of the theme, without arrow buttons. */
public final class FlatScrollBarUI extends BasicScrollBarUI {

    public static ComponentUI createUI(JComponent component) {
        return new FlatScrollBarUI();
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle track) {
        graphics.setColor(Theme.PANEL);
        graphics.fillRect(track.x, track.y, track.width, track.height);
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle thumb) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(isDragging || isThumbRollover() ? Theme.MUTED : Theme.mix(Theme.BORDER, Theme.MUTED, 0.35));
        int round = Math.min(thumb.width, thumb.height) - 4;
        g.fillRoundRect(thumb.x + 2, thumb.y + 2, thumb.width - 4, thumb.height - 4, round, round);
        g.dispose();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return none();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return none();
    }

    private static JButton none() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        button.setFocusable(false);
        return button;
    }

    @Override
    protected Dimension getMinimumThumbSize() {
        return new Dimension(28, 28);
    }

    @Override
    public Dimension getPreferredSize(JComponent component) {
        Dimension size = super.getPreferredSize(component);
        return scrollbar.getOrientation() == java.awt.Adjustable.VERTICAL ? new Dimension(12, size.height)
                : new Dimension(size.width, 12);
    }
}
