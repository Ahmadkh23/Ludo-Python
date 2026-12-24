package com.eduludo.View;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.BasicStroke;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** A drop-down list with a plain arrow in the colours of the theme. */
public final class FlatComboBoxUI extends BasicComboBoxUI {

    public static ComponentUI createUI(JComponent component) {
        return new FlatComboBoxUI();
    }

    @Override
    protected JButton createArrowButton() {
        JButton arrow = new JButton() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.SECONDARY_BUTTON);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(isEnabled() ? Theme.TEXT : Theme.MUTED);
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int x = getWidth() / 2;
                int y = getHeight() / 2;
                g.drawPolyline(new int[] {x - 5, x, x + 5}, new int[] {y - 2, y + 3, y - 2}, 3);
                g.dispose();
            }
        };
        arrow.setName("ComboBox.arrowButton");
        arrow.setBorder(BorderFactory.createEmptyBorder());
        return arrow;
    }
}
