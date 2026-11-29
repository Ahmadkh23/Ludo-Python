package com.eduludo.View;

import com.eduludo.Model.PlayerColor;
import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Shared, recolored pawn art used by the board and player list. */
public final class PiecePainter {
    private static final Map<Key, BufferedImage> CACHE = new HashMap<>();
    private static BufferedImage master;
    private PiecePainter() { }
    private record Key(PlayerColor player, int size, boolean dark) { }

    public static synchronized void clearCache() { CACHE.clear(); }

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
        BufferedImage src = loadMaster();
        BufferedImage image = new BufferedImage(key.size, key.size, BufferedImage.TYPE_INT_ARGB);
        Color base = Theme.playerAccent(key.player);
        Color outline = Theme.dark(key.player);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, 0, 0, key.size, key.size, null);
        g.dispose();
        BufferedImage colored = new BufferedImage(key.size, key.size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < key.size; y++) for (int x = 0; x < key.size; x++) {
            int argb = image.getRGB(x, y);
            int alpha = argb >>> 24;
            if (alpha == 0) continue;
            int brightness = (argb >>> 16) & 255;
            Color shade = brightness > 242 ? Theme.mix(base, Theme.WHITE, 0.68)
                    : brightness > 232 ? Theme.mix(base, Theme.WHITE, 0.38)
                    : brightness > 205 ? Theme.mix(base, Theme.WHITE, 0.16)
                    : Theme.mix(base, outline, (255 - brightness) / 150.0);
            colored.setRGB(x, y, (alpha << 24) | (shade.getRGB() & 0x00FFFFFF));
        }
        BufferedImage outlined = new BufferedImage(key.size, key.size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 1; y < key.size - 1; y++) for (int x = 1; x < key.size - 1; x++) {
            if ((image.getRGB(x, y) >>> 24) != 0) continue;
            boolean edge = false;
            for (int dy = -1; dy <= 1 && !edge; dy++) for (int dx = -1; dx <= 1; dx++) {
                if ((image.getRGB(x + dx, y + dy) >>> 24) > 32) { edge = true; break; }
            }
            if (edge) outlined.setRGB(x, y, (150 << 24) | (outline.getRGB() & 0x00FFFFFF));
        }
        Graphics2D finish = outlined.createGraphics();
        finish.drawImage(colored, 0, 0, null);
        finish.dispose();
        return outlined;
    }

    private static BufferedImage loadMaster() {
        if (master != null) return master;
        try (var input = PiecePainter.class.getResourceAsStream("/com/eduludo/assets/pieces/kenney-pawn-master.png")) {
            if (input == null) throw new IllegalStateException("Missing bundled pawn master artwork");
            master = ImageIO.read(input);
            return master;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to load bundled pawn master artwork", e);
        }
    }
}
