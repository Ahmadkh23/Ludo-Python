package com.eduludo.View;

import com.eduludo.Model.PlayerColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws each playing piece as a small blocky 3D character - an actor on the board - instead of a plain
 * pawn. The shirt is always the player's colour so the teams stay easy to tell apart, while hair, skin,
 * outfit details and trousers differ from piece to piece, so the four pieces of a player are four
 * different characters.
 * <p>
 * The character is built from boxes like a toy figure: a head of 8 x 8 x 8 "pixels", a body of 8 x 12 x 4,
 * and arms and legs of 4 x 12 x 4. Every frame the boxes are posed (arms and legs swing from the shoulders
 * and hips, the head turns and nods, the whole figure can spin, hop or tumble), seen from slightly above
 * and to the side, and drawn back to front with simple lighting. The pixel-art details (face, hair, shirt
 * design) are painted onto the box faces. Nothing is loaded from an artwork file, so the figure stays sharp
 * at any size and follows the colours of the current palette. The player list uses a cached image of the
 * resting pose.
 */
public final class PiecePainter {

    private static final Map<Key, BufferedImage> CACHE = new HashMap<>();

    /** Where the feet touch the ground, as a fraction of the drawing box. */
    private static final double GROUND = 0.97;
    /** One character pixel as a fraction of the drawing box; the figure is about 36 of them tall on screen. */
    private static final double PX = 0.94 / 36;
    /** The camera looks at the figure a little from its right ... */
    private static final double VIEW_YAW = -0.45;
    /** ... and a little from above, so the front, one side and the top of every box show. */
    private static final double VIEW_PITCH = 0.32;
    /** Light from the upper left, in front of the figure. */
    private static final double[] LIGHT = normalize(-0.35, 0.75, 0.6);

    private static final Color[] SKINS = {
        new Color(0xF6D2B8), new Color(0xE9B58F), new Color(0xC98C60), new Color(0x8E5B3C)};
    private static final Color[] HAIRS = {
        new Color(0x3B2A20), new Color(0xF2C14E), new Color(0xE8E8F2), new Color(0x26262E),
        new Color(0xE07A3F), new Color(0xF4A6C8), new Color(0x7FD3E6), new Color(0x9B7BE0)};
    private static final Color[] PANTS = {
        new Color(0x3A4A6B), new Color(0x2E2E36), new Color(0x6B4F3A), new Color(0xD8D8E2)};
    private static final Color BLACK = new Color(0x1E1E24);
    private static final Color EYE_WHITE = new Color(0xFAFAFF);
    private static final Color MOUTH = new Color(0xB5485A);
    private static final Color BLUSH = new Color(0xF28CA0);

    private PiecePainter() {
    }

    private record Key(PlayerColor player, int number, int size, boolean dark) { }

    /** The look of one character: who it is never changes during a game. */
    private record Style(Color skin, Color hair, Color pants, Color shoes, int hairStyle, int shirtStyle) { }

    /**
     * One frame of the character's body language. Distances are in character pixels (the figure is 32 tall)
     * and angles are radians.
     *
     * @param bob       vertical offset of the whole figure, negative is up (a hop)
     * @param squash    vertical scale, 1 is normal, below 1 squashes and above 1 stretches
     * @param leftArm   how far the left arm is raised sideways, 0 hangs down and about 3 points up
     * @param rightArm  how far the right arm is raised sideways
     * @param leftLeg   how far the left leg is spread outwards
     * @param rightLeg  how far the right leg is spread outwards
     * @param leftLift  how far the left foot is lifted
     * @param rightLift how far the right foot is lifted
     * @param blink     0 is eyes open, 1 is eyes closed
     * @param look      where the character looks, 1 is towards the left of the screen and -1 the right;
     *                  the head turns too
     * @param tilt      sideways tilt of the head
     * @param nod       how far the head dips down
     * @param turn      1 faces the camera, -1 shows the back; going on below -1 completes a full turn
     * @param excited   draws an open, happy mouth
     * @param roll      rotation of the whole figure around its middle, for tumbling through the air
     * @param dazed     knocked-out "X X" eyes and a wobbly mouth
     * @param swing     arms and legs swinging forwards and backwards, as when walking
     */
    public record Pose(double bob, double squash, double leftArm, double rightArm, double leftLeg, double rightLeg,
                       double leftLift, double rightLift, double blink, double look, double tilt, double nod,
                       double turn, boolean excited, double roll, boolean dazed, double swing) {

        public static final Pose REST = new Pose(0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, false);

        public Pose(double bob, double squash, double leftArm, double rightArm, double leftLeg, double rightLeg,
                    double leftLift, double rightLift, double blink, double look, double tilt, double nod,
                    double turn, boolean excited) {
            this(bob, squash, leftArm, rightArm, leftLeg, rightLeg, leftLift, rightLift, blink, look, tilt, nod,
                    turn, excited, 0, false, 0);
        }

        public Pose(double bob, double squash, double leftArm, double rightArm, double leftLeg, double rightLeg,
                    double leftLift, double rightLift, double blink, double look, double tilt, double nod,
                    double turn, boolean excited, double roll, boolean dazed) {
            this(bob, squash, leftArm, rightArm, leftLeg, rightLeg, leftLift, rightLift, blink, look, tilt, nod,
                    turn, excited, roll, dazed, 0);
        }

        /** The same pose with the mouth open or closed, for talking. */
        public Pose withMouthOpen(boolean open) {
            return new Pose(bob, squash, leftArm, rightArm, leftLeg, rightLeg, leftLift, rightLift, blink, look,
                    tilt, nod, turn, open, roll, dazed, swing);
        }
    }

    public static synchronized void clearCache() {
        CACHE.clear();
    }

    /** The first piece of the player, standing still; used in the player list. */
    public static synchronized BufferedImage image(PlayerColor player, int size) {
        int actualSize = Math.max(1, size);
        return CACHE.computeIfAbsent(new Key(player, 1, actualSize, Theme.isDarkMode()), PiecePainter::render);
    }

    public static void draw(Graphics2D g, PlayerColor player, double cx, double cy, double height) {
        draw(g, player, 1, cx, cy, height, Pose.REST);
    }

    /** Draws piece {@code number} of the player centred on (cx, cy) in the given pose, straight onto the board. */
    public static void draw(Graphics2D g, PlayerColor player, int number, double cx, double cy, double height,
                            Pose pose) {
        double size = Math.max(1, height);
        // The shadow stays on the ground and shrinks while the figure is in the air.
        double lift = Math.min(1, Math.max(0, -pose.bob()) / 5);
        double sw = size * 0.56 * (1 - 0.35 * lift);
        g.setColor(Theme.withAlpha(Theme.PIECE_SHADOW, (int) (Theme.PIECE_SHADOW.getAlpha() * (1 - 0.4 * lift))));
        g.fill(new Ellipse2D.Double(cx - sw / 2, cy + size * (GROUND - 0.5) - size * 0.07, sw, size * 0.14));

        Graphics2D f = (Graphics2D) g.create();
        f.translate(cx - size * 0.5, cy - size * 0.5);
        f.scale(size, size);
        paintFigure(f, player, number, pose, 1 / size);
        f.dispose();
    }

    private static BufferedImage render(Key key) {
        int s = key.size;
        BufferedImage image = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(s, s);
        paintFigure(g, key.player, key.number, Pose.REST, 1.0 / s);
        g.dispose();
        return image;
    }

    private static Style style(PlayerColor player, int number) {
        int o = player.ordinal();
        int n = Math.max(1, number) - 1;
        return new Style(SKINS[(o + n * 3) % SKINS.length], HAIRS[(o * 3 + n * 5) % HAIRS.length],
                PANTS[(o + n) % PANTS.length], n % 2 == 0 ? BLACK : new Color(0xF2F2F7),
                (n + o) % 4, (n + 2 * o) % 4);
    }

    // ------------------------------------------------------------------ the 3D model

    private enum Face { FRONT, BACK, RIGHT, LEFT, TOP, BOTTOM }

    /** Paints the pixel art of one face; (0, 0) is its top-left corner as seen from outside the box. */
    @FunctionalInterface
    private interface Art {
        void paint(Graphics2D g, Face face, double w, double h);
    }

    /** One box of the figure, from (x0, y0, z0) to (x1, y1, z1), y up and z towards the front. */
    private record Box(double x0, double y0, double z0, double x1, double y1, double z1, Xf place, Art art) { }

    /** One visible box face on screen, ready to paint. */
    private record Quad(double[] tl, double[] tr, double[] bl, double depth, double light, double w, double h,
                        Face face, Art art) { }

    /** Paints the character in a 1 x 1 box; {@code pixel} is the size of one screen pixel in that box. */
    private static void paintFigure(Graphics2D g, PlayerColor player, int number, Pose pose, double pixel) {
        Style st = style(player, number);
        Color shirt = Theme.playerAccent(player);
        Color outline = Theme.mix(Theme.dark(player), BLACK, 0.45);

        // The whole figure: squash and stretch, spin, tumble and hop, then the camera.
        double sy = pose.squash();
        double sxz = 1 / Math.sqrt(Math.max(0.5, sy));
        double yaw = (1 - pose.turn()) * Math.PI / 2;
        Xf world = Xf.scale(sxz, sy, sxz)
                .then(Xf.rotY(yaw))
                .then(Xf.about(Xf.rotZ(-pose.roll()), 0, 16, 0))
                .then(Xf.move(0, -pose.bob(), 0))
                .then(Xf.rotY(VIEW_YAW))
                .then(Xf.rotX(VIEW_PITCH));

        List<Box> boxes = new ArrayList<>();
        // Legs swing from the hips, arms from the shoulders.
        double swing = pose.swing();
        boxes.add(new Box(-4, 0, -2, 0, 12, 2, Xf.move(0, pose.leftLift(), 0)
                .then(Xf.about(Xf.rotX(swing), -2, 12, 0)).then(Xf.about(Xf.rotZ(-pose.leftLeg()), -2, 12, 0)),
                (g2, f, w, h) -> leg(g2, f, w, h, st)));
        boxes.add(new Box(0, 0, -2, 4, 12, 2, Xf.move(0, pose.rightLift(), 0)
                .then(Xf.about(Xf.rotX(-swing), 2, 12, 0)).then(Xf.about(Xf.rotZ(pose.rightLeg()), 2, 12, 0)),
                (g2, f, w, h) -> leg(g2, f, w, h, st)));
        boxes.add(new Box(-4, 12, -2, 4, 24, 2, Xf.ID, (g2, f, w, h) -> body(g2, f, w, h, st, shirt)));
        boxes.add(new Box(-8, 12, -2, -4, 24, 2, Xf.about(Xf.rotX(-swing), -6, 22, 0)
                .then(Xf.about(Xf.rotZ(-pose.leftArm()), -5, 22, 0)), (g2, f, w, h) -> arm(g2, f, w, h, st, shirt)));
        boxes.add(new Box(4, 12, -2, 8, 24, 2, Xf.about(Xf.rotX(swing), 6, 22, 0)
                .then(Xf.about(Xf.rotZ(pose.rightArm()), 5, 22, 0)), (g2, f, w, h) -> arm(g2, f, w, h, st, shirt)));

        // The head turns to look around, nods and tilts on the neck.
        Xf head = Xf.about(Xf.rotY(-pose.look() * 0.35), 0, 24, 0)
                .then(Xf.about(Xf.rotX(pose.nod() * 0.12), 0, 24, 0))
                .then(Xf.about(Xf.rotZ(-pose.tilt()), 0, 24, 0))
                .then(Xf.move(0, -pose.nod() * 0.5, 0));
        boxes.add(new Box(-4, 24, -4, 4, 32, 4, head, (g2, f, w, h) -> head(g2, f, w, h, st, pose)));
        Color hairSide = Theme.mix(st.hair(), BLACK, 0.1);
        switch (st.hairStyle()) {
            case 1 -> boxes.add(new Box(-4, 18, -4.6, 4, 25, -3.6, Xf.ID, (g2, f, w, h) -> fill(g2, w, h, hairSide)));
            case 2 -> {
                Color cap = st.pants();
                boxes.add(new Box(-4.3, 29, -4.3, 4.3, 32.6, 4.3, head, (g2, f, w, h) -> fill(g2, w, h, cap)));
                boxes.add(new Box(-4.3, 29, 4.3, 4.3, 29.9, 7.3, head,
                        (g2, f, w, h) -> fill(g2, w, h, Theme.mix(cap, BLACK, 0.2))));
            }
            case 3 -> {
                Art ear = (g2, f, w, h) -> {
                    fill(g2, w, h, st.hair());
                    if (f == Face.FRONT) {
                        block(g2, 0.5, 0.5, 1, 1.5, BLUSH);
                    }
                };
                boxes.add(new Box(-4, 32, -1, -2, 34.5, 1, head, ear));
                boxes.add(new Box(2, 32, -1, 4, 34.5, 1, head, ear));
            }
            default -> { }
        }

        // Project every face, keep the ones turned towards the camera, and paint them back to front.
        List<Quad> quads = new ArrayList<>();
        for (Box b : boxes) {
            Xf xf = b.place().then(world);
            for (Face face : Face.values()) {
                double[][] c = corners(b, face);
                double[] tl = xf.apply(c[0]);
                double[] tr = xf.apply(c[1]);
                double[] bl = xf.apply(c[2]);
                double[] u = sub(tr, tl);
                double[] v = sub(bl, tl);
                // On screen y points down, so a face turned towards the camera winds clockwise.
                double facing = u[0] * -v[1] - -u[1] * v[0];
                if (facing <= 1e-6) {
                    continue;
                }
                double[] n = normalize(cross(v, u));
                double light = 0.62 + 0.38 * Math.max(-1, Math.min(1, dot(n, LIGHT)));
                double depth = tl[2] + (tr[2] - tl[2]) / 2 + (bl[2] - tl[2]) / 2;
                quads.add(new Quad(tl, tr, bl, depth, light, c[3][0], c[3][1], face, b.art()));
            }
        }
        quads.sort((a, b) -> Double.compare(a.depth(), b.depth()));

        Graphics2D fig = (Graphics2D) g.create();
        fig.translate(0.5, GROUND);
        fig.scale(PX, -PX); // character pixels, y up
        float edge = (float) Math.max(pixel / PX, 0.35);
        for (Quad q : quads) {
            paintQuad(fig, q, outline, edge);
        }
        fig.dispose();
    }

    private static void paintQuad(Graphics2D g, Quad q, Color outline, float edge) {
        double[] u = sub(q.tr(), q.tl());
        double[] v = sub(q.bl(), q.tl());
        Graphics2D f = (Graphics2D) g.create();
        f.transform(new AffineTransform(u[0] / q.w(), u[1] / q.w(), v[0] / q.h(), v[1] / q.h(),
                q.tl()[0], q.tl()[1]));
        q.art().paint(f, q.face(), q.w(), q.h());
        // Faces turned away from the light are darker; this is what makes the blocks look solid.
        f.setColor(new Color(0, 0, 0, (int) Math.max(0, Math.min(200, (1 - q.light()) * 255))));
        f.fill(new Rectangle2D.Double(0, 0, q.w(), q.h()));
        f.dispose();

        Path2D shape = new Path2D.Double();
        shape.moveTo(q.tl()[0], q.tl()[1]);
        shape.lineTo(q.tr()[0], q.tr()[1]);
        shape.lineTo(q.tr()[0] + v[0], q.tr()[1] + v[1]);
        shape.lineTo(q.bl()[0], q.bl()[1]);
        shape.closePath();
        g.setColor(outline);
        g.setStroke(new BasicStroke(edge, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape);
    }

    /** The top-left, top-right and bottom-left corners of a face as seen from outside, and its width and height. */
    private static double[][] corners(Box b, Face face) {
        double x0 = b.x0();
        double y0 = b.y0();
        double z0 = b.z0();
        double x1 = b.x1();
        double y1 = b.y1();
        double z1 = b.z1();
        double w = x1 - x0;
        double h = y1 - y0;
        double d = z1 - z0;
        return switch (face) {
            case FRONT -> new double[][] {{x0, y1, z1}, {x1, y1, z1}, {x0, y0, z1}, {w, h}};
            case BACK -> new double[][] {{x1, y1, z0}, {x0, y1, z0}, {x1, y0, z0}, {w, h}};
            case RIGHT -> new double[][] {{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z1}, {d, h}};
            case LEFT -> new double[][] {{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z0}, {d, h}};
            case TOP -> new double[][] {{x0, y1, z0}, {x1, y1, z0}, {x0, y1, z1}, {w, d}};
            case BOTTOM -> new double[][] {{x0, y0, z1}, {x1, y0, z1}, {x0, y0, z0}, {w, d}};
        };
    }

    // ------------------------------------------------------------------ pixel art on the faces

    private static void leg(Graphics2D g, Face f, double w, double h, Style st) {
        if (f == Face.BOTTOM) {
            fill(g, w, h, st.shoes());
            return;
        }
        fill(g, w, h, st.pants());
        if (f != Face.TOP) {
            block(g, 0, 9, w, 3, st.shoes());
        }
    }

    private static void arm(Graphics2D g, Face f, double w, double h, Style st, Color shirt) {
        if (f == Face.TOP) {
            fill(g, w, h, shirt);
            return;
        }
        if (f == Face.BOTTOM) {
            fill(g, w, h, st.skin());
            return;
        }
        fill(g, w, h, st.skin());
        block(g, 0, 0, w, 4, shirt);
        block(g, 0, 10, w, 2, Theme.mix(st.skin(), BLACK, 0.10));
    }

    private static void body(Graphics2D g, Face f, double w, double h, Style st, Color shirt) {
        if (f == Face.BOTTOM) {
            fill(g, w, h, st.pants());
            return;
        }
        fill(g, w, h, shirt);
        if (f == Face.TOP) {
            return;
        }
        block(g, 0, 10, w, 2, Theme.mix(st.pants(), BLACK, 0.25));
        if (f != Face.FRONT) {
            return;
        }
        Color light = Theme.mix(shirt, Theme.WHITE, 0.45);
        Color dark = Theme.mix(shirt, BLACK, 0.30);
        switch (st.shirtStyle()) {
            case 0 -> { // hoodie with strings
                block(g, 2, 0, 4, 1, st.skin());
                block(g, 2, 1, 1, 3, Theme.WHITE);
                block(g, 5, 1, 1, 3, Theme.WHITE);
                block(g, 1, 6, 6, 3, dark);
            }
            case 1 -> { // striped jumper
                block(g, 0, 3, 8, 1, light);
                block(g, 0, 6, 8, 1, light);
                block(g, 2, 0, 4, 1, st.skin());
            }
            case 2 -> { // a heart on the front
                block(g, 3, 0, 2, 2, st.skin());
                block(g, 2, 4, 1, 1, Theme.WHITE);
                block(g, 4, 4, 1, 1, Theme.WHITE);
                block(g, 2, 5, 3, 1, Theme.WHITE);
                block(g, 3, 6, 1, 1, Theme.WHITE);
            }
            default -> { // jacket over a white T-shirt
                block(g, 2, 0, 4, 10, Theme.WHITE);
                block(g, 3, 0, 2, 1, st.skin());
                block(g, 1.8, 0, 0.4, 10, dark);
                block(g, 5.8, 0, 0.4, 10, dark);
            }
        }
    }

    private static void head(Graphics2D g, Face f, double w, double h, Style st, Pose pose) {
        Color hair = st.hair();
        int style = st.hairStyle();
        switch (f) {
            case TOP, BACK -> {
                fill(g, w, h, hair);
                if (f == Face.BACK) {
                    block(g, 0, 6, w, 2, Theme.mix(hair, BLACK, 0.2));
                }
            }
            case BOTTOM -> fill(g, w, h, st.skin());
            case LEFT, RIGHT -> {
                fill(g, w, h, st.skin());
                if (style == 1) {
                    fill(g, w, h, hair); // long hair covers the sides
                    return;
                }
                // Hair on top, and over the back half of the side; the back is on the right of the right
                // face and on the left of the left face.
                int rows = style == 3 ? 3 : 2;
                block(g, 0, 0, w, rows, hair);
                double back = style == 0 ? 3 : 4;
                block(g, f == Face.RIGHT ? w - back : 0, 0, back, 7, hair);
                if (!pose.dazed()) {
                    block(g, f == Face.RIGHT ? 3 : w - 4, 4, 1, 2, Theme.mix(st.skin(), BLACK, 0.15)); // ear
                }
            }
            case FRONT -> {
                fill(g, w, h, st.skin());
                switch (style) {
                    case 0 -> { // short with a fringe
                        block(g, 0, 0, 8, 2, hair);
                        block(g, 0, 2, 1, 2, hair);
                        block(g, 7, 2, 1, 2, hair);
                        block(g, 1, 2, 2, 1, hair);
                    }
                    case 1 -> { // long, framing the face
                        block(g, 0, 0, 8, 2, hair);
                        block(g, 0, 2, 1, 6, hair);
                        block(g, 7, 2, 1, 6, hair);
                        block(g, 4, 2, 3, 1, hair);
                    }
                    case 2 -> { // under a cap
                        block(g, 0, 2, 1, 2, hair);
                        block(g, 7, 2, 1, 2, hair);
                    }
                    default -> { // bangs, zig-zag fringe
                        block(g, 0, 0, 8, 2, hair);
                        block(g, 0, 2, 1, 3, hair);
                        block(g, 7, 2, 1, 3, hair);
                        block(g, 2, 2, 1, 1, hair);
                        block(g, 5, 2, 1, 1, hair);
                    }
                }
                face(g, pose);
            }
        }
    }

    private static void face(Graphics2D g, Pose pose) {
        double look = Math.max(-1, Math.min(1, pose.look()));
        double open = 1 - Math.max(0, Math.min(1, pose.blink()));
        if (pose.dazed()) {
            // Knocked out: "X X" eyes and a wobbly mouth.
            g.setStroke(new BasicStroke(0.45f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(BLACK);
            for (double x : new double[] {1, 5}) {
                g.draw(new Line2D.Double(x, 4, x + 2, 6));
                g.draw(new Line2D.Double(x + 2, 4, x, 6));
            }
            block(g, 2.5, 6.6, 1, 0.6, MOUTH);
            block(g, 3.5, 6.2, 1, 0.6, MOUTH);
            block(g, 4.5, 6.6, 1, 0.6, MOUTH);
            return;
        }
        if (open < 0.35) {
            block(g, 1, 4.5, 2, 0.6, BLACK);
            block(g, 5, 4.5, 2, 0.6, BLACK);
        } else {
            double h = 2 * open;
            double top = 5 - h / 2;
            block(g, 1, top, 2, h, EYE_WHITE);
            block(g, 5, top, 2, h, EYE_WHITE);
            double shift = 0.5 - 0.5 * look;
            block(g, 1 + shift, top, 1, h, BLACK);
            block(g, 5 + shift, top, 1, h, BLACK);
        }
        block(g, 1, 6, 1, 1, Theme.withAlpha(BLUSH, 170));
        block(g, 6, 6, 1, 1, Theme.withAlpha(BLUSH, 170));
        if (pose.excited()) {
            block(g, 3, 6, 2, 1.6, MOUTH);
        } else {
            block(g, 3, 6.4, 2, 0.6, MOUTH);
        }
    }

    private static void fill(Graphics2D g, double w, double h, Color color) {
        block(g, 0, 0, w, h, color);
    }

    private static void block(Graphics2D g, double x, double y, double w, double h, Color fill) {
        g.setColor(fill);
        // A hair bigger than the block, so neighbouring blocks never show a hairline gap between them.
        g.fill(new Rectangle2D.Double(x - 0.02, y - 0.02, w + 0.04, h + 0.04));
    }

    // ------------------------------------------------------------------ small 3D maths

    /** A 3D affine transform (a 3 x 3 matrix and a translation). */
    private record Xf(double a, double b, double c, double tx, double d, double e, double f, double ty,
                      double g, double h, double i, double tz) {

        static final Xf ID = new Xf(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0);

        static Xf move(double x, double y, double z) {
            return new Xf(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z);
        }

        static Xf scale(double x, double y, double z) {
            return new Xf(x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0);
        }

        static Xf rotX(double r) {
            double c = Math.cos(r);
            double s = Math.sin(r);
            return new Xf(1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0);
        }

        static Xf rotY(double r) {
            double c = Math.cos(r);
            double s = Math.sin(r);
            return new Xf(c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0);
        }

        static Xf rotZ(double r) {
            double c = Math.cos(r);
            double s = Math.sin(r);
            return new Xf(c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0);
        }

        /** {@code r} applied around the point (x, y, z) instead of around the origin. */
        static Xf about(Xf r, double x, double y, double z) {
            return move(-x, -y, -z).then(r).then(move(x, y, z));
        }

        /** This transform followed by {@code o}. */
        Xf then(Xf o) {
            return new Xf(
                    o.a * a + o.b * d + o.c * g, o.a * b + o.b * e + o.c * h, o.a * c + o.b * f + o.c * i,
                    o.a * tx + o.b * ty + o.c * tz + o.tx,
                    o.d * a + o.e * d + o.f * g, o.d * b + o.e * e + o.f * h, o.d * c + o.e * f + o.f * i,
                    o.d * tx + o.e * ty + o.f * tz + o.ty,
                    o.g * a + o.h * d + o.i * g, o.g * b + o.h * e + o.i * h, o.g * c + o.h * f + o.i * i,
                    o.g * tx + o.h * ty + o.i * tz + o.tz);
        }

        double[] apply(double[] p) {
            return new double[] {
                a * p[0] + b * p[1] + c * p[2] + tx,
                d * p[0] + e * p[1] + f * p[2] + ty,
                g * p[0] + h * p[1] + i * p[2] + tz};
        }
    }

    private static double[] sub(double[] p, double[] q) {
        return new double[] {p[0] - q[0], p[1] - q[1], p[2] - q[2]};
    }

    private static double[] cross(double[] p, double[] q) {
        return new double[] {p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]};
    }

    private static double dot(double[] p, double[] q) {
        return p[0] * q[0] + p[1] * q[1] + p[2] * q[2];
    }

    private static double[] normalize(double... p) {
        double l = Math.sqrt(dot(p, p));
        return l == 0 ? new double[] {0, 0, 1} : new double[] {p[0] / l, p[1] / l, p[2] / l};
    }
}
