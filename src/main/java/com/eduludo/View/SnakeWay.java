package com.eduludo.View;

import java.awt.geom.AffineTransform;
import java.util.List;

/**
 * The way of a moving snake: from square to square with round corners and a soft wave, and how far the snake is on it
 * after some time. The snake starts softly, glides without stopping on the squares between, and stops softly.
 */
final class SnakeWay {

    /** Speed between start and stop, in squares per second. */
    static final double SQUARES_PER_SECOND = 6.6;
    /** Length of a snake that is stretched out. */
    static final double LENGTH = 124;

    private static final double SQUARE = 56.8;
    private static final double SOFT = 0.26;

    /** Length of the way up to every point. */
    private final double[] lengths;
    /** The smooth way, one place every two units. */
    private final double[][] places;
    private final double end;
    private final double speed;
    private final double soft;

    /**
     * @param points the middles of the squares, in units (a square is 56.8 units wide)
     * @param speed  units per second
     */
    SnakeWay(List<double[]> points, double speed) {
        this(points, speed, new AffineTransform());
    }

    /** As above; {@code drawing} brings units to the drawing. */
    SnakeWay(List<double[]> points, double speed, AffineTransform drawing) {
        this.speed = speed;
        lengths = new double[points.size()];
        for (int i = 1; i < lengths.length; i++) {
            lengths[i] = lengths[i - 1] + distance(points.get(i - 1), points.get(i));
        }
        end = Math.max(1, lengths[lengths.length - 1]);
        // a short move starts and stops faster, so even one square stays above four squares a second
        soft = Math.min(SOFT, 0.45 * end / speed);
        int n = Math.max(2, (int) Math.ceil(end / 2));
        double[][] middle = new double[n + 1][];
        for (int i = 0; i <= n; i++) {
            double s = end * i / n;
            double window = Math.min(24, Math.min(s, end - s));
            double[] sum = new double[2];
            for (int j = -6; j <= 6; j++) {
                double weight = (1 - Math.abs(j) / 7.0) / 7;
                double[] e = along(points, s + j * window / 6);
                sum[0] += e[0] * weight;
                sum[1] += e[1] * weight;
            }
            middle[i] = sum;
        }
        places = new double[n + 1][];
        for (int i = 0; i <= n; i++) {
            double[] a = middle[Math.max(0, i - 5)];
            double[] b = middle[Math.min(n, i + 5)];
            double length = Math.max(1e-6, distance(a, b));
            double s = end * i / n;
            double u = Math.max(0, Math.min(1, Math.min(s, end - s) / 45));
            double wave = Math.sin(s * 2 * Math.PI / 58) * 5 * u * u * (3 - 2 * u);
            double[] place = {middle[i][0] - (b[1] - a[1]) / length * wave, middle[i][1] + (b[0] - a[0]) / length * wave};
            drawing.transform(place, 0, place, 0, 1);
            places[i] = place;
        }
    }

    static double unitsPerSecond() {
        return SQUARES_PER_SECOND * SQUARE;
    }

    private static double distance(double[] a, double[] b) {
        return Math.hypot(b[0] - a[0], b[1] - a[1]);
    }

    private double[] along(List<double[]> points, double s) {
        double at = Math.max(0, Math.min(end, s));
        int i = 1;
        while (i < lengths.length - 1 && lengths[i] < at) {
            i++;
        }
        double part = (at - lengths[i - 1]) / Math.max(1e-6, lengths[i] - lengths[i - 1]);
        double[] a = points.get(i - 1);
        double[] b = points.get(i);
        return new double[] {a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part};
    }

    double end() {
        return end;
    }

    /** Seconds until the head arrives. */
    double seconds() {
        return end / speed + soft;
    }

    /** How far the head is after {@code t} seconds. */
    double head(double t) {
        double total = seconds();
        if (t <= 0) {
            return 0;
        }
        if (t >= total) {
            return end;
        }
        if (t < soft) {
            return speed * soft * ramp(t / soft);
        }
        if (t > total - soft) {
            return end - speed * soft * ramp((total - t) / soft);
        }
        return speed * (t - soft / 2);
    }

    private static double ramp(double u) {
        return u * u * u - u * u * u * u / 2;
    }

    /** How far the tail is: it follows the head and arrives last. */
    double tail(double t) {
        return head(t - LENGTH / speed);
    }

    /** Seconds until the whole snake has arrived. */
    double allSeconds() {
        return seconds() + LENGTH / speed;
    }

    /** How many squares the head has reached. */
    int reached(double head) {
        int i = 0;
        while (i < lengths.length - 1 && head >= lengths[i + 1] - 8) {
            i++;
        }
        return i;
    }

    double[] at(double s) {
        double u = Math.max(0, Math.min(places.length - 1, s / end * (places.length - 1)));
        int i = Math.min(places.length - 2, (int) u);
        double part = u - i;
        double[] a = places[i];
        double[] b = places[i + 1];
        return new double[] {a[0] + (b[0] - a[0]) * part, a[1] + (b[1] - a[1]) * part};
    }

    /** The direction of the way, 0 = right, clockwise. */
    double angle(double s) {
        double[] a = at(Math.max(0, s - 14));
        double[] b = at(Math.min(end, s + 10));
        return Math.atan2(b[1] - a[1], b[0] - a[0]);
    }
}
