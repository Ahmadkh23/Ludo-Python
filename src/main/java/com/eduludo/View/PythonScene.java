package com.eduludo.View;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.BitSet;

/**
 * Plays the {@link PythonFilm} behind the buttons of the start page. A thread of its own prepares every picture in
 * the size of the panel, so the buttons react at once. It only works while the page is visible.
 */
class PythonScene extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The part of the picture with something in it; what is above and below may be covered or cut off. */
    static final double TOP = 0.08;
    static final double BOTTOM = 0.775;

    private final transient Object lock = new Object();
    private transient volatile Picture picture;
    private transient volatile Thread player;
    private transient PythonFilm film;
    private boolean filmIsDark;
    private volatile int frame;
    private volatile int reservedBelow;
    private boolean started;

    PythonScene() {
        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    startPlaying();
                } else {
                    player = null; // the thread ends itself
                }
            }
        });
    }

    /** True while the mascot is still on its way; the buttons appear when it has arrived. */
    final boolean isIntro() {
        return started && frame < arrival();
    }

    /** Goes straight to the end of the introduction. */
    final void skipIntro() {
        if (isIntro()) {
            frame = film(Theme.isDarkMode()).loopStart();
            introEnded();
        }
    }

    /** Called on the event thread when the mascot has arrived. */
    void introEnded() {
    }

    /** Height at the bottom that is needed for the buttons. */
    final void setReservedBelow(int height) {
        reservedBelow = height;
    }

    private int arrival() {
        return film(Theme.isDarkMode()).loopStart() - film(Theme.isDarkMode()).framesPerSecond(); // the cap is on
    }

    private synchronized PythonFilm film(boolean dark) {
        if (film == null || filmIsDark != dark) {
            film = new PythonFilm(dark);
            filmIsDark = dark;
        }
        return film;
    }

    private void startPlaying() {
        if (!started) {
            started = true;
            frame = 0;
            picture = null;
        }
        Thread t = new Thread(this::play, "start-page");
        t.setDaemon(true);
        player = t;
        t.start();
    }

    private void play() {
        long next = System.nanoTime();
        while (player == Thread.currentThread()) {
            Window window = SwingUtilities.getWindowAncestor(this);
            boolean minimised = window instanceof Frame f && (f.getExtendedState() & Frame.ICONIFIED) != 0;
            PythonFilm current = film(Theme.isDarkMode());
            if (!minimised && getWidth() > 0 && getHeight() > 0) {
                int now = frame;
                Rectangle area = update(current, now);
                if (!area.isEmpty()) {
                    repaint(area.x, area.y, area.width, area.height);
                }
                if (now == frame) { // otherwise the introduction was just skipped
                    frame = current.after(now);
                    if (now == arrival()) {
                        SwingUtilities.invokeLater(this::introEnded);
                    }
                }
            }
            long step = 1_000_000_000L / current.framesPerSecond();
            next = Math.max(next + step, System.nanoTime() - step); // after a pause: go on, do not catch up
            long wait = (next - System.nanoTime()) / 1_000_000;
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
        release();
    }

    /** The film needs much memory, so it is not kept while another screen is open. The last picture stays. */
    private void release() {
        synchronized (this) {
            if (player != null) {
                return; // it is already playing again
            }
            film = null;
        }
        synchronized (lock) {
            if (picture != null) {
                picture.film = null;
            }
        }
    }

    /** Brings the picture to {@code frame} and returns the part of the panel that has to be painted again. */
    private Rectangle update(PythonFilm film, int frame) {
        AffineTransform screen = getGraphicsConfiguration() == null ? new AffineTransform()
                : getGraphicsConfiguration().getDefaultTransform();
        int w = Math.max(1, (int) Math.round(getWidth() * screen.getScaleX()));
        int h = Math.max(1, (int) Math.round(getHeight() * screen.getScaleY()));
        int free = Math.max(1, (int) (h - reservedBelow * screen.getScaleY()));
        synchronized (lock) {
            BufferedImage source = film.frame(frame);
            BitSet changes = film.takeChanges();
            Picture p = picture;
            if (p == null || p.film != film || p.width != w || p.height != h || p.free != free) {
                picture = new Picture(film, source, w, h, free);
                return new Rectangle(0, 0, getWidth(), getHeight());
            }
            Rectangle area = p.copy(source, changes);
            int x = (int) Math.floor(area.x / screen.getScaleX());
            int y = (int) Math.floor(area.y / screen.getScaleY());
            return area.isEmpty() ? area : new Rectangle(x, y,
                    (int) Math.ceil((area.x + area.width) / screen.getScaleX()) - x,
                    (int) Math.ceil((area.y + area.height) / screen.getScaleY()) - y);
        }
    }

    /**
     * The film in the size of the panel, in the pixels of the screen. Only the changed tiles are enlarged again:
     * that takes a small part of the time Java needs to enlarge the whole picture 24 times a second.
     */
    private static final class Picture {
        private PythonFilm film;
        private final int width;
        private final int height;
        private final int free;
        private final BufferedImage image;
        private final int[] pixels;
        private final int left;
        private final int top;
        private final double scale;
        private final int[] columns;
        private final int[] columnParts;

        private Picture(PythonFilm film, BufferedImage source, int width, int height, int free) {
            this.film = film;
            this.width = width;
            this.height = height;
            this.free = free;
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            // As wide as the window, unless the mascot would then not fit above the buttons.
            scale = Math.min((double) width / source.getWidth(), free / ((BOTTOM - TOP) * source.getHeight()));
            int iw = (int) Math.ceil(scale * source.getWidth());
            int ih = (int) Math.ceil(scale * source.getHeight());
            left = (width - iw) / 2;
            top = (int) Math.min(0, free - BOTTOM * ih);
            Graphics2D g = image.createGraphics();
            if (left > 0) {
                g.setPaint(edge(source, true, 0, top, top + ih));
                g.fillRect(0, 0, left, height);
                g.setPaint(edge(source, true, source.getWidth() - 4, top, top + ih));
                g.fillRect(left + iw - 1, 0, width - left - iw + 1, height);
            }
            if (top + ih < height) {
                g.setPaint(edge(source, false, source.getHeight() - 4, left, left + iw));
                g.fillRect(0, top + ih - 1, width, height - top - ih + 1);
            }
            g.dispose();
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            columns = new int[width];
            columnParts = new int[width];
            for (int x = 0; x < width; x++) {
                double at = Math.max(0, Math.min(source.getWidth() - 1.001, (x - left + 0.5) / scale - 0.5));
                columns[x] = (int) at;
                columnParts[x] = (int) ((at - (int) at) * 256);
            }
            enlarge(source, 0, 0, source.getWidth(), source.getHeight());
        }

        private Rectangle copy(BufferedImage source, BitSet changes) {
            int size = film.tileSize();
            int perRow = film.width() / size;
            Rectangle area = new Rectangle();
            for (int t = changes.nextSetBit(0); t >= 0; t = changes.nextSetBit(t + 1)) {
                int last = Math.min(changes.nextClearBit(t), (t / perRow + 1) * perRow) - 1; // neighbours in one go
                Rectangle r = enlarge(source, t % perRow * size, t / perRow * size, (last % perRow + 1) * size,
                        (t / perRow + 1) * size);
                area = area.isEmpty() ? r : area.union(r);
                t = last;
            }
            return area;
        }

        /** Enlarges a part of the film picture, with soft transitions between its pixels (bilinear). */
        private Rectangle enlarge(BufferedImage source, int fromX, int fromY, int toX, int toY) {
            int[] in = ((DataBufferInt) source.getRaster().getDataBuffer()).getData();
            int sw = source.getWidth();
            int right = left + (int) Math.ceil(scale * sw);
            int bottom = top + (int) Math.ceil(scale * source.getHeight());
            int x0 = Math.max(Math.max(0, left), left + (int) Math.floor((fromX - 1) * scale));
            int x1 = Math.min(Math.min(width, right), left + (int) Math.ceil((toX + 1) * scale));
            int y0 = Math.max(Math.max(0, top), top + (int) Math.floor((fromY - 1) * scale));
            int y1 = Math.min(Math.min(height, bottom), top + (int) Math.ceil((toY + 1) * scale));
            for (int y = y0; y < y1; y++) {
                double at = Math.max(0, Math.min(source.getHeight() - 1.001, (y - top + 0.5) / scale - 0.5));
                int row = (int) at * sw;
                int down = (int) ((at - (int) at) * 256);
                for (int x = x0, o = y * width + x0; x < x1; x++, o++) {
                    int i = row + columns[x];
                    int across = columnParts[x];
                    pixels[o] = blend(blend(in[i], in[i + 1], across), blend(in[i + sw], in[i + sw + 1], across), down);
                }
            }
            return new Rectangle(x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0));
        }

        private static int blend(int a, int b, int part) {
            int redBlue = (a & 0xFF00FF) * (256 - part) + (b & 0xFF00FF) * part >>> 8 & 0xFF00FF;
            int green = (a & 0xFF00) * (256 - part) + (b & 0xFF00) * part >>> 8 & 0xFF00;
            return redBlue | green;
        }
    }

    /** The colours along one side of the picture, to continue the background beyond it without a visible border. */
    private static LinearGradientPaint edge(BufferedImage image, boolean vertical, int at, int from, int to) {
        int n = 24;
        float[] stops = new float[n];
        Color[] colors = new Color[n];
        int length = vertical ? image.getHeight() : image.getWidth();
        for (int i = 0; i < n; i++) {
            stops[i] = i / (n - 1f);
            int start = Math.min(length - 16, i * (length - 16) / (n - 1));
            long r = 0;
            long g = 0;
            long b = 0;
            for (int a = start; a < start + 16; a++) {
                for (int c = at; c < at + 4; c++) {
                    int rgb = vertical ? image.getRGB(c, a) : image.getRGB(a, c);
                    r += rgb >> 16 & 255;
                    g += rgb >> 8 & 255;
                    b += rgb & 255;
                }
            }
            colors[i] = new Color((int) (r / 64), (int) (g / 64), (int) (b / 64));
        }
        return vertical ? new LinearGradientPaint(0, from, 0, to, stops, colors)
                : new LinearGradientPaint(from, 0, to, 0, stops, colors);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (picture == null) { // before the first picture, or when the page is painted without a window
            PythonFilm current = film(Theme.isDarkMode());
            update(current, started ? frame : current.loopStart());
        }
        synchronized (lock) {
            graphics.drawImage(picture.image, 0, 0, getWidth(), getHeight(), null);
        }
    }
}
