package com.eduludo.View;

import com.eduludo.Model.GameRecord;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Random;

/** The celebration on the results screen: the podium with the players' characters, and falling confetti. */
final class Celebration {

    private Celebration() {
    }

    /** The first three players on a podium: second place left, winner in the middle, third place right. */
    static final class Podium extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int[] COLUMN = {1, 0, 2};
        private static final int[] STEP = {74, 50, 32};
        private static final int FIGURE = 70;
        private final transient List<GameRecord.RankedPlayer> ranking;

        Podium(List<GameRecord.RankedPlayer> ranking) {
            this.ranking = ranking.stream().filter(p -> p.place() <= 3).toList();
            setName("podium");
            setPreferredSize(new Dimension(420, 172));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int width = Math.min(130, getWidth() / 3);
            int left = (getWidth() - 3 * width) / 2;
            for (GameRecord.RankedPlayer p : ranking) {
                int i = p.place() - 1;
                int x = left + COLUMN[i] * width;
                int top = getHeight() - STEP[i];
                Color block = Theme.color(p.color());
                g.setColor(block);
                g.fillRoundRect(x + 3, top, width - 6, STEP[i] + 12, 12, 12);
                g.drawImage(PiecePainter.image(p.color(), FIGURE), x + (width - FIGURE) / 2, top - FIGURE + 3, null);
                g.setColor(Theme.contrastText(block));
                centre(g, String.valueOf(p.place()), Theme.HEADING, x, top + 25, width);
            }
            // the winner's crown floats above the head
            Graphics2D crown = (Graphics2D) g.create();
            crown.translate(getWidth() / 2.0, getHeight() - STEP[0] - FIGURE - 4.0);
            crown.setColor(Theme.ACCENT_GOLD);
            crown.fillPolygon(new int[] {-15, -15, -7, 0, 7, 15, 15}, new int[] {4, -12, -4, -16, -4, -12, 4}, 7);
            crown.dispose();
            g.dispose();
        }

        private static void centre(Graphics2D g, String text, java.awt.Font font, int x, int y, int width) {
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, x + (width - fm.stringWidth(text)) / 2, y);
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
