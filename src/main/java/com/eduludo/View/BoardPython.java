package com.eduludo.View;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.BitSet;

/**
 * The big Team Python snake beside the board. It rests at one of two places, and when it is asked to, it leaves and
 * comes back at the other one. The film is prepared by a thread of its own, only while the board is on the screen.
 */
final class BoardPython {

    /** The part of the scene it uses, in scene units. */
    static final int WIDTH = 296;

    /** The film: rest above, leave, come in below, rest below, go back up. Every part begins with a whole picture. */
    private static final int LEAVE = 120;
    private static final int REST_BELOW = 276;
    private static final int BACK = 396;
    private static final int LENGTH = 468;
    /** The poses that fit both ways out: the python only goes when it is in one of them. */
    private static final int POSE = 60;

    private final Object lock = new Object();
    private PythonFilm film;
    private boolean filmIsDark;
    private Picture picture;
    private volatile Thread player;
    private volatile int frame;
    private volatile boolean leaving;
    private volatile int height = 1080;

    void start() {
        if (player == null) {
            Thread t = new Thread(this::play, "board-python");
            t.setDaemon(true);
            player = t;
            t.start();
        }
    }

    void stop() {
        player = null; // the thread ends itself
    }

    /** Asks it to go to its other place. */
    void changePlace() {
        leaving = true;
    }

    boolean isMoving() {
        int f = frame;
        return leaving || f >= LEAVE && f < REST_BELOW || f >= BACK;
    }

    /** True while it rests at the lower place. */
    boolean isBelow() {
        return frame >= REST_BELOW && frame < BACK;
    }

    /** Height of the scene in pixels of the screen. */
    void setHeight(int pixels) {
        height = Math.max(200, Math.min(2160, pixels));
    }

    private int next(int f) {
        if (leaving && f < LEAVE && f % POSE == 0) {
            leaving = false;
            return LEAVE;
        }
        if (leaving && f >= REST_BELOW && f < BACK && (f - REST_BELOW) % POSE == 0) {
            leaving = false;
            return BACK;
        }
        if (f + 1 == LEAVE || f + 1 == LENGTH) {
            return 0;
        }
        return f + 1 == BACK ? REST_BELOW : f + 1;
    }

    private void play() {
        long due = System.nanoTime();
        while (player == Thread.currentThread()) {
            boolean dark = Theme.isDarkMode();
            if (film == null || filmIsDark != dark) {
                film = PythonFilm.beside(dark);
                filmIsDark = dark;
            }
            int pixels = height;
            BufferedImage source = film.frame(frame);
            BitSet changes = film.takeChanges();
            synchronized (lock) {
                if (picture == null || picture.film != film || picture.height != pixels) {
                    picture = new Picture(film, source, pixels);
                } else {
                    picture.copy(source, changes);
                }
            }
            frame = next(frame);
            long step = 1_000_000_000L / film.framesPerSecond();
            due = Math.max(due + step, System.nanoTime() - step);
            long wait = (due - System.nanoTime()) / 1_000_000;
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    /**
     * The film in the size of the screen. Only what moved is enlarged again. The right edge fades out beside the board,
     * whose edge leans to the left.
     */
    private static final class Picture {
        private static final double EDGE = 270;
        private static final double LEAN = 0.0352;
        private static final double SOFT = 24;
        private final PythonFilm film;
        private final int width;
        private final int height;
        private final double scale;
        private final BufferedImage image;
        private final int[] pixels;

        private Picture(PythonFilm film, BufferedImage source, int height) {
            this.film = film;
            this.height = height;
            scale = height / BoardScene.HEIGHT;
            width = (int) Math.ceil(EDGE * scale);
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            enlarge(source, 0, 0, source.getWidth(), source.getHeight());
        }

        private void copy(BufferedImage source, BitSet changes) {
            int size = film.tileSize();
            int perRow = film.width() / size;
            for (int t = changes.nextSetBit(0); t >= 0; t = changes.nextSetBit(t + 1)) {
                int last = Math.min(changes.nextClearBit(t), (t / perRow + 1) * perRow) - 1; // neighbours in one go
                enlarge(source, t % perRow * size, t / perRow * size, (last % perRow + 1) * size, (t / perRow + 1) * size);
                t = last;
            }
        }

        private void enlarge(BufferedImage source, int fromX, int fromY, int toX, int toY) {
            int[] in = ((DataBufferInt) source.getRaster().getDataBuffer()).getData();
            int sw = source.getWidth();
            int x0 = Math.max(0, (int) Math.floor((fromX - 1) * scale));
            int x1 = Math.min(width, (int) Math.ceil((toX + 1) * scale));
            int y0 = Math.max(0, (int) Math.floor((fromY - 1) * scale));
            int y1 = Math.min(height, (int) Math.ceil((toY + 1) * scale));
            int step = (int) Math.round(65536 / scale);
            for (int y = y0; y < y1; y++) {
                double v = Math.max(0, Math.min(source.getHeight() - 1.001, (y + 0.5) / scale - 0.5));
                int row = (int) v * sw;
                int down = (int) ((v - (int) v) * 256);
                int edge = (int) ((EDGE - LEAN * v) * scale);
                int soft = (int) (SOFT * scale);
                int u = Math.max(0, (int) Math.round(((x0 + 0.5) / scale - 0.5) * 65536));
                for (int x = x0, o = y * width + x0; x < x1; x++, o++, u += step) {
                    if (x >= edge) {
                        pixels[o] = 0;
                        continue;
                    }
                    int i = row + (u >> 16);
                    int across = u >> 8 & 255;
                    int rgb = blend(blend(in[i], in[i + 1], across), blend(in[i + sw], in[i + sw + 1], across), down);
                    int left = edge - x;
                    if (left < soft) {
                        int part = left * 256 / soft;
                        pixels[o] = part * 255 >> 8 << 24 | blend(0, rgb, part);
                    } else {
                        pixels[o] = 0xFF000000 | rgb;
                    }
                }
            }
        }

        private static int blend(int a, int b, int part) {
            int redBlue = (a & 0xFF00FF) * (256 - part) + (b & 0xFF00FF) * part >>> 8 & 0xFF00FF;
            int green = (a & 0xFF00) * (256 - part) + (b & 0xFF00) * part >>> 8 & 0xFF00;
            return redBlue | green;
        }
    }

    /** Draws it over the left side of the scene; (x, y) and {@code k} place the scene in the drawing. */
    void paint(Graphics2D g, double x, double y, double k) {
        synchronized (lock) {
            if (player == null && (picture == null || filmIsDark != Theme.isDarkMode())) {
                // the board is painted without a window
                film = PythonFilm.beside(Theme.isDarkMode());
                filmIsDark = Theme.isDarkMode();
                picture = new Picture(film, film.frame(0), Math.max(200, (int) Math.round(BoardScene.HEIGHT * k * 1.25)));
            }
            if (picture == null) {
                return; // the first picture is on its way
            }
            AffineTransform t = AffineTransform.getTranslateInstance(x, y);
            double scale = BoardScene.HEIGHT * k / picture.height;
            t.scale(scale, scale);
            AffineTransform before = g.getTransform();
            AffineTransform all = new AffineTransform(before);
            all.concatenate(t);
            if (Math.abs(all.getScaleX() - 1) < 0.005 && all.getShearX() == 0) { // it has the size of the screen: only copy it
                g.setTransform(new AffineTransform());
                g.drawImage(picture.image, (int) Math.round(all.getTranslateX()), (int) Math.round(all.getTranslateY()), null);
                g.setTransform(before);
            } else {
                g.drawImage(picture.image, t, null);
            }
        }
    }
}
