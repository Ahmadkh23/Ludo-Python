package com.eduludo.View;

import com.eduludo.Model.PlayerColor;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Draws the pieces: little snakes. A waiting snake is a small 3D picture. A moving one is a head (a picture for each of
 * 16 directions) and a body that is drawn along its way.
 */
final class SnakePainter {

    /** Width of a snake picture, measured in squares of the board. */
    static final double PICTURE = 3.113;

    /** One file per colour with all pictures in rows of six: two waiting, then 16 heads without and with tongue. */
    private static final int WIDTH = 298;
    private static final int HEIGHT = 270;
    private static final int PER_ROW = 6;
    private static final int DIRECTIONS = 16;
    private static final double HEAD = 1.22;

    private record Key(PlayerColor colour, int picture, int width) {
    }

    private static final Map<Key, BufferedImage> CACHE = new HashMap<>();

    private SnakePainter() {
    }

    /** A coiled snake standing on (x, y); {@code width} is the width of the whole picture. */
    static void waiting(Graphics2D g, PlayerColor colour, boolean tongue, double x, double y, double width, double turn) {
        draw(g, colour, tongue ? 1 : 0, x, y, width, turn);
    }

    /** Only the head, looking along {@code angle} (0 = right, clockwise). */
    static void head(Graphics2D g, PlayerColor colour, boolean tongue, double angle, double x, double y, double width) {
        double step = 2 * Math.PI / DIRECTIONS;
        long nearest = Math.round(angle / step);
        int picture = 2 + (int) Math.floorMod(nearest, (long) DIRECTIONS) * 2 + (tongue ? 1 : 0);
        draw(g, colour, picture, x, y, width * HEAD, angle - nearest * step);
    }

    private static void draw(Graphics2D g, PlayerColor colour, int picture, double x, double y, double width, double turn) {
        double device = Math.max(1, Math.abs(g.getTransform().getScaleX()));
        // sizes in steps, so a breathing snake does not need a new picture for every frame
        int size = Math.max(16, (int) Math.ceil(width * device / 24) * 24);
        BufferedImage image = picture(colour, picture, Math.min(WIDTH, size));
        AffineTransform t = AffineTransform.getTranslateInstance(x, y);
        t.rotate(turn);
        t.scale(width / image.getWidth(), width / image.getWidth());
        t.translate(-image.getWidth() / 2.0, -image.getHeight() / 2.0);
        g.drawImage(image, t, null);
    }

    private static synchronized BufferedImage picture(PlayerColor colour, int picture, int width) {
        if (CACHE.size() > 600) {
            CACHE.clear(); // after many different window sizes
        }
        return CACHE.computeIfAbsent(new Key(colour, picture, width), k -> {
            BufferedImage all = ScenePictures.get("snake-" + colour.name().toLowerCase(Locale.ROOT) + ".png");
            BufferedImage one = all.getSubimage(picture % PER_ROW * WIDTH, picture / PER_ROW * HEIGHT, WIDTH, HEIGHT);
            return ScenePictures.scaled(one, width, (int) Math.round(width * (double) HEIGHT / WIDTH));
        });
    }

    /** The coiled snake of a player as a square picture for lists. */
    static BufferedImage image(PlayerColor colour, int size) {
        BufferedImage all = ScenePictures.get("snake-" + colour.name().toLowerCase(Locale.ROOT) + ".png");
        return ScenePictures.scaled(all.getSubimage(83, 65, 140, 140), size, size);
    }

    // ------------------------------------------------------------------ the body of a moving snake

    private static Color base(PlayerColor c) {
        return new Color(switch (c) {
            case RED -> 0xEE5666;
            case GREEN -> 0x3BC08A;
            case YELLOW -> 0xF9C846;
            case BLUE -> 0x5486F5;
        });
    }

    private static Color dark(PlayerColor c) {
        return new Color(switch (c) {
            case RED -> 0xA8323F;
            case GREEN -> 0x1E8259;
            case YELLOW -> 0xC08A14;
            case BLUE -> 0x2B53B8;
        });
    }

    private static Color light(PlayerColor c) {
        return new Color(switch (c) {
            case RED -> 0xFF9AA4;
            case GREEN -> 0x8FEBC2;
            case YELLOW -> 0xFFEBA0;
            case BLUE -> 0xA8C4FF;
        });
    }

    /**
     * The body between two places of the way.
     *
     * @param unit size of one unit of the way in the drawing (a square is 56.8 units)
     */
    static void body(Graphics2D g, PlayerColor colour, SnakeWay way, double tail, double head, double unit) {
        int n = (int) Math.ceil((head - tail) / 2.5);
        if (n < 2) {
            return;
        }
        double[][] p = new double[n + 1][];
        double[] r = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double s = tail + (head - tail) * i / n;
            p[i] = way.at(s);
            r[i] = thickness(s - tail);
        }
        Color shade = new Color(10, 20, 48, 26);
        for (int i = 0; i < 3; i++) {
            fill(g, p, r, 6 * unit, -3 * unit, 1.05, (1 + 2.4 * i) * unit, unit, shade);
        }
        fill(g, p, r, 0, 0, 1.07, 0, unit, dark(colour));
        fill(g, p, r, -0.8 * unit, -0.9 * unit, 0.9, 0, unit, base(colour));
        g.setColor(dark(colour));
        for (double s = Math.ceil((tail + 8) / 19) * 19; s < head - 12; s += 19) {
            double[] at = way.at(s);
            double angle = way.angle(s);
            double half = thickness(s - tail) * 0.5 * unit;
            Path2D mark = new Path2D.Double();
            mark.moveTo(-half, 0);
            mark.lineTo(0, -half);
            mark.lineTo(half, 0);
            mark.lineTo(0, half);
            mark.closePath();
            AffineTransform t = AffineTransform.getTranslateInstance(at[0], at[1]);
            t.rotate(angle);
            g.fill(t.createTransformedShape(mark));
        }
        Color shine = light(colour);
        for (int i = 0; i < 3; i++) {
            fill(g, p, r, -3 * unit, -3.8 * unit, 0.5 - 0.14 * i, 0, unit, Theme.withAlpha(shine, 80));
        }
    }

    private static double thickness(double fromTail) {
        return 2.5 + 11.5 * Math.pow(Math.min(1, Math.max(0, fromTail) / 88), 0.7);
    }

    /** One smooth shape around the middle line of the body. */
    private static void fill(Graphics2D g, double[][] p, double[] r, double dx, double dy, double width, double more,
                             double unit, Color colour) {
        int n = p.length;
        Path2D shape = new Path2D.Double(Path2D.WIND_NON_ZERO, 2 * n + 4);
        for (int side = 0; side < 2; side++) {
            for (int j = 0; j < n; j++) {
                int i = side == 0 ? j : n - 1 - j;
                double[] a = p[Math.max(0, i - 1)];
                double[] b = p[Math.min(n - 1, i + 1)];
                double length = Math.max(1e-6, Math.hypot(b[0] - a[0], b[1] - a[1]));
                double out = (r[i] * width * unit + more) * (side == 0 ? 1 : -1);
                double x = p[i][0] + dx - (b[1] - a[1]) / length * out;
                double y = p[i][1] + dy + (b[0] - a[0]) / length * out;
                if (side == 0 && j == 0) {
                    shape.moveTo(x, y);
                } else {
                    shape.lineTo(x, y);
                }
            }
        }
        shape.closePath();
        g.setColor(colour);
        g.fill(shape);
    }
}
