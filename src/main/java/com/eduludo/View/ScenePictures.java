package com.eduludo.View;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The 3D pictures of the game (boards, snakes, dice, scenes). The big ones are kept only while they are used. */
final class ScenePictures {

    private static final String FOLDER = "/com/eduludo/assets/scene/";
    /** Half the width of the soft edge between two parts of {@link #cast}. */
    private static final int SOFT = 14;
    private static final Map<String, Reference<BufferedImage>> LOADED = new ConcurrentHashMap<>();

    private ScenePictures() {
    }

    /** For example {@code get("die-normal-6.png")}. */
    static BufferedImage get(String name) {
        Reference<BufferedImage> kept = LOADED.get(name);
        BufferedImage image = kept == null ? null : kept.get();
        if (image == null) {
            try (InputStream in = ScenePictures.class.getResourceAsStream(FOLDER + name)) {
                if (in == null) {
                    throw new IllegalStateException("Missing picture: " + name);
                }
                image = ImageIO.read(new javax.imageio.stream.MemoryCacheImageInputStream(in));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            LOADED.put(name, name.endsWith(".jpg") ? new WeakReference<>(image) : new SoftReference<>(image));
        }
        return image;
    }

    /** The picture for the day or the night, for example {@code of("board-easy")}. */
    static BufferedImage of(String name) {
        return get(name + (Theme.isDarkMode() ? "-night.jpg" : "-day.jpg"));
    }

    /**
     * The picture {@code name}-empty with the snakes of the given colours: the part between two cuts comes from the
     * picture with snakes of that colour, with soft edges. A null colour leaves its place empty.
     */
    static BufferedImage cast(String name, com.eduludo.Model.PlayerColor[] colours, int[] cuts) {
        BufferedImage empty = of(name + "-empty");
        int w = empty.getWidth();
        int h = empty.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(empty, 0, 0, null);
        for (int i = 0; i < colours.length; i++) {
            if (colours[i] == null) {
                continue;
            }
            BufferedImage full = of(name + "-" + colours[i].name().toLowerCase(java.util.Locale.ROOT));
            int from = cuts[i];
            int width = cuts[i + 1] - from;
            BufferedImage part = new BufferedImage(width + 2 * SOFT, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D p = part.createGraphics();
            p.drawImage(full, SOFT - from, 0, null);
            p.setComposite(java.awt.AlphaComposite.DstIn);
            float edge = 2f * SOFT / part.getWidth();
            java.awt.Color none = new java.awt.Color(0, 0, 0, 0);
            p.setPaint(new java.awt.LinearGradientPaint(0, 0, part.getWidth(), 0, new float[] {0, edge, 1 - edge, 1},
                    new java.awt.Color[] {none, java.awt.Color.BLACK, java.awt.Color.BLACK, none}));
            p.fillRect(0, 0, part.getWidth(), h);
            p.dispose();
            g.drawImage(part, from - SOFT, 0, null);
        }
        g.dispose();
        return result;
    }

    /** A smaller copy that keeps fine lines clean: halved until it is close to the size, then drawn smoothly. */
    static BufferedImage scaled(BufferedImage source, int width, int height) {
        if (source.getWidth() <= 400 && width < source.getWidth()) { // small pictures: the average of all pixels
            java.awt.Image small = source.getScaledInstance(Math.max(1, width), Math.max(1, height),
                    java.awt.Image.SCALE_AREA_AVERAGING);
            BufferedImage result = new BufferedImage(Math.max(1, width), Math.max(1, height),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = result.createGraphics();
            g.drawImage(new javax.swing.ImageIcon(small).getImage(), 0, 0, null); // the icon waits for the pixels
            g.dispose();
            return result;
        }
        BufferedImage from = source;
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_RGB;
        while (from.getWidth() >= 2 * width && from.getHeight() >= 2 * height) {
            from = draw(from, from.getWidth() / 2, from.getHeight() / 2, type);
        }
        return draw(from, Math.max(1, width), Math.max(1, height), type);
    }

    private static BufferedImage draw(BufferedImage from, int width, int height, int type) {
        BufferedImage to = new BufferedImage(width, height, type);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, width, height, null);
        g.dispose();
        return to;
    }
}
