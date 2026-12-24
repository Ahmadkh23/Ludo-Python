package com.eduludo.View;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;

/**
 * The mute button. It draws the state straight from {@link Sounds}, so the buttons on different screens always
 * agree, also after Ctrl+M.
 */
public final class SoundToggle extends JButton {

    private static final long serialVersionUID = 1L;

    public SoundToggle() {
        setName("soundToggle");
        setIcon(new SpeakerIcon());
        setBackground(Theme.SECONDARY_BUTTON);
        setForeground(Theme.TEXT);
        setOpaque(false);
        setRolloverEnabled(true);
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorder(BorderFactory.createEmptyBorder(3, 8, 7, 8));
        setPreferredSize(new Dimension(44, 32));
        setToolTipText("Sound");
        getAccessibleContext().setAccessibleName("Sound on or off");
        addActionListener(e -> {
            Sounds.setMuted(!Sounds.isMuted());
            Sounds.play(Sounds.Effect.ENTER); // heard only when the sound was just switched on
            repaint();
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Theme.paintSwitch(graphics, this, getWidth());
        super.paintComponent(graphics);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        return Sounds.isMuted() ? "Sound is off - click to switch it on (Ctrl+M)" : "Switch all sound off (Ctrl+M)";
    }

    private static final class SpeakerIcon implements Icon {
        @Override
        public int getIconWidth() {
            return 20;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }

        @Override
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate(x, y);
            g.setColor(Sounds.isMuted() ? Theme.DANGER : c.getForeground());
            g.fill(new Polygon(new int[] {1, 5, 10, 10, 5, 1}, new int[] {6, 6, 2, 16, 12, 12}, 6));
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (Sounds.isMuted()) {
                g.drawLine(13, 6, 18, 12);
                g.drawLine(18, 6, 13, 12);
            } else {
                g.drawArc(8, 5, 7, 8, -55, 110);
                g.drawArc(7, 2, 12, 14, -55, 110);
            }
            g.dispose();
        }
    }
}
