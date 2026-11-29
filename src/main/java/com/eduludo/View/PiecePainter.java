package com.eduludo.View;

import com.eduludo.Model.PlayerColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws each playing piece as a small character - an actor on the board - instead of a plain pawn,
 * in the player's colour. The board and the player list share these images.
 * <p>
 * The character is drawn with shapes rather than loaded from a picture, so it stays sharp at any size,
 * follows the player colours of the current palette, and needs no artwork file. Every measurement below
 * is a fraction of the requested size, which is what keeps the 24-pixel figure in the player list and the
 * much larger one on the board looking like the same character.
 */
public final class PiecePainter {

    private static final Map<Key, BufferedImage> CACHE = new HashMap<>();

    private PiecePainter() {
    }

    private record Key(PlayerColor player, int size, boolean dark) { }

    public static synchronized void clearCache() {
        CACHE.clear();
    }

    public static synchronized BufferedImage image(PlayerColor player, int size) {
        int actualSize = Math.max(1, size);
        return CACHE.computeIfAbsent(new Key(player, actualSize, Theme.isDarkMode()), PiecePainter::render);
    }

    public static void draw(Graphics2D g, PlayerColor player, double cx, double cy, double height) {
        int size = Math.max(1, (int) Math.round(height));
        g.setColor(Theme.PIECE_SHADOW);
        g.fill(new Ellipse2D.Double(cx - size * 0.23, cy + size * 0.23, size * 0.46, size * 0.12));
        Image image = image(player, size);
        g.drawImage(image, (int) Math.round(cx - size * 0.5), (int) Math.round(cy - size * 0.5), null);
    }

    private static BufferedImage render(Key key) {
        int s = key.size;
        BufferedImage image = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        Color base = Theme.playerAccent(key.player);
        Color outline = Theme.dark(key.player);
        Color head = Theme.mix(base, Theme.WHITE, 0.20);
        Color limb = Theme.mix(base, outline, 0.28);
        float line = Math.max(1f, s * 0.042f);
        g.setStroke(new BasicStroke(line, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        // Feet, then arms, so the body overlaps both and the silhouette stays simple.
        fillAndOutline(g, roundRect(s, 0.325, 0.825, 0.150, 0.110, 0.070), limb, outline);
        fillAndOutline(g, roundRect(s, 0.525, 0.825, 0.150, 0.110, 0.070), limb, outline);
        fillAndOutline(g, ellipse(s, 0.170, 0.520, 0.170, 0.230), limb, outline);
        fillAndOutline(g, ellipse(s, 0.660, 0.520, 0.170, 0.230), limb, outline);

        // Body and head.
        fillAndOutline(g, roundRect(s, 0.285, 0.470, 0.430, 0.400, 0.260), base, outline);
        fillAndOutline(g, ellipse(s, 0.265, 0.065, 0.470, 0.470), head, outline);

        // A face only shows up once the figure is big enough for it to read.
        if (s >= 18) {
            g.setColor(outline);
            g.fill(ellipse(s, 0.373, 0.228, 0.105, 0.130));
            g.fill(ellipse(s, 0.522, 0.228, 0.105, 0.130));
            g.setColor(Theme.WHITE);
            g.fill(ellipse(s, 0.396, 0.252, 0.042, 0.048));
            g.fill(ellipse(s, 0.545, 0.252, 0.042, 0.048));
            g.setColor(outline);
            g.setStroke(new BasicStroke(Math.max(1f, s * 0.035f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Arc2D.Double(s * 0.400, s * 0.330, s * 0.200, s * 0.140, 200, 140, Arc2D.OPEN));
        }

        // A soft highlight on the head, the same trick the board uses to make a square look rounded.
        g.setColor(Theme.withAlpha(Theme.WHITE, 90));
        g.fill(ellipse(s, 0.330, 0.115, 0.150, 0.110));

        g.dispose();
        return image;
    }

    private static void fillAndOutline(Graphics2D g, java.awt.Shape shape, Color fill, Color outline) {
        g.setColor(fill);
        g.fill(shape);
        g.setColor(outline);
        g.draw(shape);
    }

    private static Ellipse2D.Double ellipse(int s, double x, double y, double w, double h) {
        return new Ellipse2D.Double(s * x, s * y, s * w, s * h);
    }

    private static RoundRectangle2D.Double roundRect(int s, double x, double y, double w, double h, double arc) {
        return new RoundRectangle2D.Double(s * x, s * y, s * w, s * h, s * arc, s * arc);
    }
}
