package com.eduludo.View;

import com.eduludo.Model.GameRecord;
import com.eduludo.Model.PlayerColor;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;

/** The celebration on the results screen: the podium with the players' snakes, and falling confetti. */
final class Celebration {

    private Celebration() {
    }

    /** The 3D podium with the snakes of the players at their places and the big python beside it. */
    static final class Podium extends JComponent {
        private static final long serialVersionUID = 1L;
        /** Second place left, the winner in the middle, third place right and the fourth beside it. */
        private static final int[] PLACE = {2, 1, 3, 4};
        private static final int[] CUTS = {566, 820, 1104, 1392, 1660};
        private final transient PlayerColor[] colours = new PlayerColor[PLACE.length];
        private transient BufferedImage picture;
        private boolean pictureIsDark;

        Podium(List<GameRecord.RankedPlayer> ranking) {
            for (int i = 0; i < PLACE.length; i++) {
                for (GameRecord.RankedPlayer p : ranking) {
                    if (p.place() == PLACE[i]) {
                        colours[i] = p.color();
                    }
                }
            }
            setName("podium");
            setPreferredSize(new Dimension(680, 270));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (picture == null || pictureIsDark != Theme.isDarkMode()) {
                pictureIsDark = Theme.isDarkMode();
                picture = ScenePictures.cast("winner", colours, CUTS);
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // the part from 150 to 1880 and from 205 to 890 of the picture is always shown
            double k = Math.min(getWidth() / 1730.0, getHeight() / 685.0);
            g.clip(new java.awt.geom.RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), Theme.RADIUS_LARGE,
                    Theme.RADIUS_LARGE));
            BoardCanvas.paintScene(g, picture, getWidth() / 2.0 - 1015 * k, getHeight() / 2.0 - 547 * k, k, getWidth(),
                    getHeight());
            g.dispose();
        }
    }

    /** Confetti over the whole dialog. It is a glass pane without listeners, so the buttons below stay usable. */
    static final class Confetti extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int PIECES = 130;
        private static final int FRAMES = 330;
        private static final Color[] COLORS = {new Color(0xE84A5F), new Color(0x2BA37A), new Color(0xF2B632),
            new Color(0x4C7BE8), new Color(0xB06BE0)};
        private final double[][] pieces = new double[PIECES][5]; // x (0-1), start height, speed, sway, size
        private final Timer timer = new Timer(33, e -> step());
        private int frame;

        Confetti() {
            Random random = new Random();
            for (double[] p : pieces) {
                p[0] = random.nextDouble();
                p[1] = -random.nextDouble() * 500;
                p[2] = 2.5 + random.nextDouble() * 2.5;
                p[3] = random.nextDouble() * Math.PI * 2;
                p[4] = 6 + random.nextDouble() * 5;
            }
        }

        /** Starts when the dialog is shown and stops by itself after about eleven seconds or when it closes. */
        @Override
        public void addNotify() {
            super.addNotify();
            timer.start();
        }

        @Override
        public void removeNotify() {
            timer.stop();
            super.removeNotify();
        }

        private void step() {
            if (++frame >= FRAMES) {
                timer.stop();
                setVisible(false);
            }
            repaint();
        }

        /** Only the paper is painted; the pane itself never takes the mouse. */
        @Override
        public boolean contains(int x, int y) {
            return false;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < pieces.length; i++) {
                double[] p = pieces[i];
                Graphics2D c = (Graphics2D) g.create();
                c.translate(p[0] * getWidth() + Math.sin(frame * 0.06 + p[3]) * 16, p[1] + p[2] * frame);
                c.rotate(frame * 0.09 + p[3]);
                c.scale(1, Math.cos(frame * 0.13 + p[3])); // the paper turns over while it falls
                c.setColor(COLORS[i % COLORS.length]);
                c.fillRect((int) (-p[4] / 2), (int) (-p[4] / 4), (int) p[4], (int) (p[4] / 2) + 1);
                c.dispose();
            }
            g.dispose();
        }
    }
}
