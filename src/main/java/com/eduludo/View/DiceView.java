package com.eduludo.View;

import com.eduludo.Model.dice.DiceRoll;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.FontMetrics;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Shows the normal die and, on MEDIUM/HARD, the Boost / UltraBoost die next to it, with a short rolling animation.
 */
public final class DiceView extends JComponent {

    private static final long serialVersionUID = 1L;
    /** Width of a die picture, compared to the die in it. */
    private static final double PICTURE = 1.55;

    private final transient Map<String, BufferedImage> pictures = new HashMap<>();
    private final transient Random random = new Random();
    private final Timer rollTimer;
    private int normal = 1;
    private int multiplierFace;
    private int multiplierFaces;
    private String multiplierName;
    private int levelMultiplierFaces;
    private String levelMultiplierName;
    private int rollingFrames;
    private transient DiceRoll target;

    public DiceView() {
        setPreferredSize(new Dimension(260, 86));
        setMinimumSize(new Dimension(220, 72));
        rollTimer = new Timer(55, e -> {
            if (rollingFrames-- > 0) {
                normal = random.nextInt(6) + 1;
                if (multiplierFaces > 0) {
                    multiplierFace = random.nextInt(multiplierFaces) + 1;
                }
            } else {
                ((Timer) e.getSource()).stop();
                if (target != null) {
                    normal = target.normal();
                    multiplierFace = target.multiplierFace();
                }
            }
            repaint();
        });
    }

    /** Which multiplier die this level uses (0 faces = none). */
    public void configure(String multiplierName, int multiplierFaces) {
        this.levelMultiplierName = multiplierName;
        this.levelMultiplierFaces = multiplierFaces;
        this.multiplierName = multiplierName;
        this.multiplierFaces = multiplierFaces;
        this.multiplierFace = multiplierFaces > 0 ? 1 : 0;
        this.normal = 1;
        this.target = null;
        repaint();
    }

    /** Animates and then shows the given roll. */
    public void showRoll(DiceRoll roll) {
        this.target = roll;
        if (roll.hasMultiplier()) {
            // the surprise bonus roll uses the UltraBoost die even on levels that normally use another one
            multiplierName = roll.multiplierName();
            multiplierFaces = roll.bonus() ? 6 : levelMultiplierFaces;
        } else {
            multiplierName = levelMultiplierName;
            multiplierFaces = levelMultiplierFaces;
        }
        rollingFrames = 7;
        rollTimer.restart();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int size = Math.min(getHeight() - 24, 84);
        boolean showMult = multiplierFaces > 0;
        int gap = 54;
        int total = showMult ? size * 2 + gap : size;
        int x0 = (getWidth() - total) / 2;
        drawDie(g, "normal", x0, 4, size, normal);
        label(g, "Normal", x0 + size / 2, getHeight() - 5);
        if (showMult) {
            int mx = x0 + size + gap;
            drawDie(g, "UltraBoost".equals(multiplierName) ? "ultra" : "boost", mx, 4, size, multiplierFace);
            String name = multiplierName == null ? "Boost" : multiplierName;
            label(g, multiplierFace > 0 ? name + "  x" + (multiplierFace - 1) : name, mx + size / 2, getHeight() - 5);
        }
        g.dispose();
    }

    private void label(Graphics2D g, String s, int cx, int baseline) {
        g.setFont(Theme.SMALL);
        g.setColor(Theme.MUTED);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, cx - fm.stringWidth(s) / 2, baseline);
    }

    /** The 3D picture of the die; it tumbles while it rolls. */
    private void drawDie(Graphics2D g, String kind, int x, int y, int size, int value) {
        double scale = Math.max(1, g.getTransform().getScaleX());
        int pixels = Math.max(8, (int) Math.round(size * PICTURE * scale));
        BufferedImage image = pictures.computeIfAbsent(kind + Math.max(1, Math.min(6, value)) + "-" + pixels,
                k -> ScenePictures.scaled(ScenePictures.get("die-" + kind + "-" + k.charAt(kind.length()) + ".png"),
                        pixels, pixels));
        boolean rolling = rollTimer.isRunning() && rollingFrames >= 0;
        AffineTransform t = AffineTransform.getTranslateInstance(x + size / 2.0,
                y + size / 2.0 - (rolling ? 3 * Math.abs(Math.sin(rollingFrames * 1.3)) : 0));
        if (rolling) {
            t.rotate(rollingFrames * 0.9 * ("normal".equals(kind) ? 1 : -1));
        }
        t.scale(size * PICTURE / pixels, size * PICTURE / pixels);
        t.translate(-pixels / 2.0, -pixels / 2.0);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, t, null);
    }
}
