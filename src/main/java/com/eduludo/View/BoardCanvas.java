package com.eduludo.View;

import com.eduludo.Model.Board;
import com.eduludo.Model.Cell;
import com.eduludo.Model.Game;
import com.eduludo.Model.MoveOption;
import com.eduludo.Model.Phase;
import com.eduludo.Model.Piece;
import com.eduludo.Model.Player;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Square;
import com.eduludo.Model.SquareType;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.font.GlyphVector;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Draws the board and the pieces (the board part of the View). Pieces glide square by square to their new
 * position. The pieces the player may move are highlighted and can be clicked.
 * The canvas only reads the model; clicks are passed to the controller through a callback.
 */
public final class BoardCanvas extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final double[][] CASTLE_SLOTS = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};

    private transient Game game;
    private transient Consumer<Piece> onPieceClicked = p -> { };
    private transient BooleanSupplier interactive = () -> false;
    private final transient Map<Piece, Integer> shown = new IdentityHashMap<>();
    private final transient Map<Piece, Motion> motions = new IdentityHashMap<>();
    private final transient List<Hit> hits = new ArrayList<>();
    private final Timer animator;
    private int pulse;
    private long ticks;
    /** Frames drawn since the last animation tick (0 to SUBFRAMES - 1); used to draw between two ticks. */
    private int sub;
    /** The board without the pieces, drawn once and reused while nothing on it changes. */
    private transient java.awt.image.BufferedImage boardImage;
    private transient List<Object> boardImageKey;
    private final transient List<Speech> pendingSpeeches = new ArrayList<>();
    private transient Speech currentSpeech;
    private transient CompletableFuture<Void> currentPlayback;
    private long nextSpeech;
    private int nextCastleExitLine;
    private final transient SpeechAudio speechAudio = new SpeechAudio();
    private final transient Set<Piece> cheered = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private final transient java.util.Random chatter = new java.util.Random();
    private long nextChat;
    private boolean choosing;
    private final transient Map<Piece, Long> dizzyUntil = new IdentityHashMap<>();
    private final transient Map<Piece, Long> punchUntil = new IdentityHashMap<>();
    private double cs;
    private double ox;
    private double oy;

    private record Hit(Ellipse2D shape, Piece piece) {
    }

    /** One step of the game animation: speech and knockouts advance one frame. */
    private static final int TICK_MS = 50;
    /**
     * A walking piece moves one square every {@value} ticks: 150 ms per square, about 6.7 squares per second
     * (SRS FR-4.6: 4 to 8 squares per second).
     */
    static final int STEP_TICKS = 3;
    /** Squares per second of a walking piece. */
    static final double SQUARES_PER_SECOND = 1000.0 / (TICK_MS * STEP_TICKS);
    /**
     * Frames drawn per tick. The screen is redrawn about 60 times a second and the pieces are drawn between two
     * squares, so they glide instead of jumping; the game itself still moves at the same speed.
     */
    private static final int SUBFRAMES = 3;

    /** Frames (50 ms each) a captured piece reels from the hit before it flies. */
    private static final int KO_IMPACT = 6;
    /** Frames of the whole knockout, from the hit to landing in the castle. */
    private static final int KO_LENGTH = 28;
    /** Frames a piece stays dizzy after landing. */
    private static final int DIZZY_TICKS = 50;
    /** Frames the attacker holds its punch. */
    private static final int PUNCH_TICKS = 14;
    private static final String[] KO_WORDS = {"POW!", "BAM!", "K.O.!", "BONK!", "WHAM!", "BOOM!"};

    /**
     * A captured piece being knocked back to its castle: it reels from the hit at its square, then flies
     * home in a high arc while tumbling, and lands with a bounce.
     */
    private record Motion(Point2D from, Point2D to, int frame, String word) {
        /** Where the piece is, {@code between} (0 to 1) of the way to the next frame. */
        Point2D location(double between) {
            double f = frame + between;
            if (f < KO_IMPACT) {
                double shake = Math.sin(f * 2.6) * 0.08 * (1 - f / KO_IMPACT);
                return new Point2D.Double(from.getX() + shake, from.getY());
            }
            double t = Math.min(1, (f - KO_IMPACT) / (KO_LENGTH - KO_IMPACT));
            double ease = t * t * (3 - 2 * t);
            // A high arc, but never so high that the piece leaves the top of the board.
            double peak = Math.min(1.5 + 0.18 * from.distance(to), Math.max(0.6, Math.min(from.getY(), to.getY()) - 0.4));
            double arc = Math.sin(t * Math.PI) * peak;
            return new Point2D.Double(from.getX() + (to.getX() - from.getX()) * ease,
                    from.getY() + (to.getY() - from.getY()) * ease - arc);
        }

        Motion next() {
            return new Motion(from, to, frame + 1, word);
        }
    }

    public BoardCanvas() {
        setPreferredSize(new Dimension(760, 760));
        setMinimumSize(new Dimension(1, 1));
        animator = new Timer(TICK_MS / SUBFRAMES, e -> frame());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Piece p = pieceAt(e.getPoint(), true);
                if (p != null) {
                    onPieceClicked.accept(p);
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(pieceAt(e.getPoint(), true) != null
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            }
        });
    }

    public void setGame(Game game) {
        this.game = game;
        shown.clear();
        motions.clear();
        pendingSpeeches.clear();
        currentSpeech = null;
        currentPlayback = null;
        nextSpeech = ticks;
        nextCastleExitLine = 0;
        speechAudio.stop();
        cheered.clear();
        dizzyUntil.clear();
        punchUntil.clear();
        nextChat = ticks + 40;
        choosing = false;
        if (game != null) {
            for (Player p : game.players()) {
                for (Piece piece : p.pieces()) {
                    shown.put(piece, piece.position());
                    if (piece.isFinished()) {
                        cheered.add(piece);
                    }
                }
            }
            animator.start();
        } else {
            animator.stop();
        }
        repaint();
    }

    public void setOnPieceClicked(Consumer<Piece> onPieceClicked) {
        this.onPieceClicked = onPieceClicked;
    }

    /** Whether the human at the table may click pieces right now. */
    public void setInteractive(BooleanSupplier interactive) {
        this.interactive = interactive;
    }

    /** True while at least one piece is still gliding to its square. */
    public boolean isAnimating() {
        if (game == null) {
            return false;
        }
        if (!motions.isEmpty()) {
            return true;
        }
        for (Map.Entry<Piece, Integer> e : shown.entrySet()) {
            if (e.getValue() != e.getKey().position()) {
                return true;
            }
        }
        return false;
    }

    public void stop() {
        animator.stop();
        speechAudio.stop();
    }

    @Override
    public void removeNotify() {
        speechAudio.stop();
        super.removeNotify();
    }

    /** Called about 60 times a second: every SUBFRAMES-th frame is a game animation tick. */
    private void frame() {
        if (++sub >= SUBFRAMES) {
            sub = 0;
            tick();
        } else if (game != null) {
            repaint();
        }
    }

    /** How far the drawing is between the last tick and the next one, 0 to 1. */
    private double between() {
        return sub / (double) SUBFRAMES;
    }

    private void tick() {
        pulse = (pulse + 1) % 30;
        ticks++;
        if (Sounds.isMuted() && isSpeechPlaying()) {
            speechAudio.stop();
        }
        if (game == null) {
            return;
        }
        for (Map.Entry<Piece, Integer> e : shown.entrySet()) {
            int actual = e.getKey().position();
            int s = e.getValue();
            if (s == actual) {
                motions.remove(e.getKey());
                continue;
            }
            if (actual == Piece.IN_CASTLE && s != Piece.IN_CASTLE) {
                Piece victim = e.getKey();
                Motion motion = motions.get(victim);
                if (motion == null) {
                    List<Cell> path = game.board().path(victim.owner().color());
                    Cell cell = path.get(s);
                    Piece attacker = attackerOn(victim, cell);
                    if (attacker != null && shown.get(attacker) != attacker.position()) {
                        continue; // stand still until the attacker has walked up to us
                    }
                    double[] castle = game.board().castleCenter(victim.owner().color());
                    double[] slot = CASTLE_SLOTS[victim.number() - 1];
                    motion = new Motion(new Point2D.Double(cell.col() + 0.5, cell.row() + 0.5),
                            new Point2D.Double(castle[1] + slot[1], castle[0] + slot[0]), 0, pick(KO_WORDS));
                    if (attacker != null) {
                        punchUntil.put(attacker, ticks + PUNCH_TICKS);
                    }
                    reactToCapture(victim, attacker);
                }
                if (motion.frame() >= KO_LENGTH) {
                    e.setValue(actual);
                    motions.remove(victim);
                    dizzyUntil.put(victim, ticks + DIZZY_TICKS);
                } else {
                    motions.put(victim, motion.next());
                }
            } else if (s == Piece.IN_CASTLE || actual == Piece.IN_CASTLE) {
                if (s == Piece.IN_CASTLE) {
                    // The exit line belongs to the move, even if playback waits for another bubble.
                    String line = CASTLE_EXIT_LINES.get(nextCastleExitLine);
                    nextCastleExitLine = (nextCastleExitLine + 1) % CASTLE_EXIT_LINES.size();
                    pendingSpeeches.add(new Speech(e.getKey(), line, ticks, ticks + SPEECH_TICKS, true));
                }
                e.setValue(actual); // entering or being captured: jump
            } else if (ticks % STEP_TICKS == 0) {
                e.setValue(s + Integer.signum(actual - s));
            }
            if (e.getKey().isFinished() && e.getValue() == actual && cheered.add(e.getKey())) {
                say(e.getKey(), pick(FINISHED), 0);
            }
        }
        chat();
        advanceSpeech();
        repaint();
    }

    private Set<Piece> movablePieces() {
        if (game == null || game.phase() != Phase.CHOOSING_MOVE || !interactive.getAsBoolean()) {
            return Set.of();
        }
        Set<Piece> result = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (MoveOption o : game.options()) {
            result.add(o.piece());
        }
        return result;
    }

    private Piece pieceAt(Point p, boolean onlyMovable) {
        Set<Piece> movable = movablePieces();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.shape().contains(p) && (!onlyMovable || movable.contains(h.piece()))) {
                return h.piece();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        if (game == null) {
            Theme.paintTabletop(g, this);
            g.dispose();
            return;
        }
        Board board = game.board();
        int n = board.size();
        double side = Math.max(1, Math.min(getWidth(), getHeight()) - 2.0 * Theme.BOARD_MARGIN);
        cs = side / n;
        ox = (getWidth() - cs * n) / 2.0;
        oy = (getHeight() - cs * n) / 2.0;
        drawBoardImage(g, board);
        drawCastleGlow(g, board);
        drawPieces(g, board);
        g.dispose();
    }

    /**
     * Draws the table, frame, castles and squares from an image that is made once and reused for every frame
     * until the size, the board or the light/dark theme changes. Only the pieces are drawn fresh each frame,
     * which keeps the animation smooth. The image has the screen's real pixel size, so it stays sharp with
     * Windows display scaling.
     */
    private void drawBoardImage(Graphics2D g, Board board) {
        AffineTransform device = g.getTransform();
        double sx = Math.max(1e-3, Math.abs(device.getScaleX()));
        double sy = Math.max(1e-3, Math.abs(device.getScaleY()));
        List<Object> key = List.of(getWidth(), getHeight(), sx, sy, System.identityHashCode(board),
                Theme.isDarkMode(), Theme.BACKGROUND.getRGB());
        if (boardImage == null || !key.equals(boardImageKey)) {
            int w = Math.max(1, (int) Math.ceil(getWidth() * sx));
            int h = Math.max(1, (int) Math.ceil(getHeight() * sy));
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w, h,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D b = image.createGraphics();
            b.scale(sx, sy);
            b.setRenderingHints(g.getRenderingHints());
            paintBoard(b, board);
            b.dispose();
            boardImage = image;
            boardImageKey = key;
        }
        g.drawImage(boardImage, AffineTransform.getScaleInstance(1 / sx, 1 / sy), null);
    }

    /** Everything that does not move: table, frame, castles, centre and squares. */
    private void paintBoard(Graphics2D g, Board board) {
        int n = board.size();
        Theme.paintTabletop(g, this);
        // One soft shadow under the frame, with no stacked edge that can read as a second outline.
        g.setColor(Theme.withAlpha(Theme.SHADOW, 0x48));
        g.fill(new RoundRectangle2D.Double(ox - 5, oy - 5, cs * n + 14, cs * n + 14,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE));
        RoundRectangle2D frame = new RoundRectangle2D.Double(ox - 7, oy - 7, cs * n + 14, cs * n + 14,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
        g.setPaint(new GradientPaint((float) ox, (float) (oy - 7), Theme.BOARD_RIM,
                (float) ox, (float) (oy + cs * n + 7), Theme.FELT));
        g.fill(frame);
        g.setColor(Theme.BORDER);
        g.setStroke(new BasicStroke(1.2f));
        g.draw(frame);

        int off = board.difficulty().outerRings();
        for (PlayerColor c : PlayerColor.values()) {
            drawCastle(g, board, c);
        }
        drawCenter(g, off);
        Set<Cell> finishCells = new java.util.HashSet<>();
        for (PlayerColor c : PlayerColor.values()) {
            List<Cell> path = board.path(c);
            finishCells.add(path.get(path.size() - 1));
        }
        for (Square sq : board.squares()) {
            if (!finishCells.contains(sq.cell())) {
                drawSquare(g, board, sq, off, n);
            }
        }
    }

    /** The pulsing glow around the castle of the player whose turn it is (drawn around the cached castle). */
    private void drawCastleGlow(Graphics2D g, Board board) {
        if (game.phase() == Phase.GAME_OVER) {
            return;
        }
        PlayerColor color = game.currentPlayer().color();
        double[] center = board.castleCenter(color);
        double r0 = center[0] - 3;
        double c0 = center[1] - 3;
        double pulseNow = pulse + between();
        int alpha = (int) (Theme.CASTLE_GLOW_OPACITY * (0.65 + 0.35 * Math.sin(pulseNow * Math.PI / 15.0)));
        java.awt.geom.Area glow = new java.awt.geom.Area(new RoundRectangle2D.Double(x(c0 - 0.12), y(r0 - 0.12),
                6.24 * cs, 6.24 * cs, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE));
        glow.subtract(new java.awt.geom.Area(new RoundRectangle2D.Double(x(c0), y(r0), 6 * cs, 6 * cs,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE)));
        g.setColor(Theme.withAlpha(Theme.playerAccent(color), alpha));
        g.fill(glow);
    }

    private double x(double col) {
        return ox + col * cs;
    }

    private double y(double row) {
        return oy + row * cs;
    }

    private void drawCastle(Graphics2D g, Board board, PlayerColor color) {
        double[] center = board.castleCenter(color);
        double r0 = center[0] - 3;
        double c0 = center[1] - 3;
        RoundRectangle2D castle = new RoundRectangle2D.Double(x(c0), y(r0), 6 * cs, 6 * cs,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
        drawCastleShadow(g, color, c0, r0);
        g.setPaint(new GradientPaint((float) x(c0), (float) y(r0), Theme.light(color),
                (float) x(c0), (float) y(r0 + 6), Theme.color(color)));
        g.fill(castle);
        g.setColor(Theme.dark(color));
        g.setStroke(new BasicStroke(Math.max(1.5f, (float) (cs * 0.055))));
        g.draw(castle);
        RoundRectangle2D plate = new RoundRectangle2D.Double(x(c0 + 0.8), y(r0 + 0.8), 4.4 * cs, 4.4 * cs,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
        g.setColor(Theme.withAlpha(Theme.dark(color), Theme.CASTLE_SHADOW_OPACITY));
        g.fill(new RoundRectangle2D.Double(x(c0 + 0.83), y(r0 + 0.86), 4.34 * cs, 4.34 * cs,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE));
        g.setColor(Theme.PANEL);
        g.fill(plate);
        for (double[] slot : CASTLE_SLOTS) {
            double cx = x(center[1] + slot[1]);
            double cy = y(center[0] + slot[0]);
            double rad = cs * 0.62;
            g.setColor(Theme.mix(Theme.PANEL, Theme.light(color), 0.14));
            g.fill(new Ellipse2D.Double(cx - rad, cy - rad, rad * 2, rad * 2));
            g.setColor(Theme.withAlpha(Theme.color(color), Theme.CASTLE_WELL_ALPHA));
            g.setStroke(new BasicStroke(Math.max(1.2f, (float) (cs * 0.04))));
            g.draw(new Ellipse2D.Double(cx - rad, cy - rad, rad * 2, rad * 2));
        }
    }

    /** Three shared, hue-matched layers give every castle the same soft lower-right depth. */
    private void drawCastleShadow(Graphics2D g, PlayerColor color, double c0, double r0) {
        double[] spread = {0.08, 0.04, 0.0};
        int[] alpha = {14, 22, 32};
        for (int i = 0; i < spread.length; i++) {
            double edge = spread[i];
            g.setColor(Theme.withAlpha(Theme.dark(color), alpha[i]));
            g.fill(new RoundRectangle2D.Double(x(c0 + 0.08 - edge), y(r0 + 0.08 - edge),
                    (6 + 2 * edge) * cs, (6 + 2 * edge) * cs,
                    Theme.RADIUS_LARGE + (int) Math.round(edge * cs),
                    Theme.RADIUS_LARGE + (int) Math.round(edge * cs)));
        }
    }

    private void drawCenter(Graphics2D g, int off) {
        double a = off + 6;
        double b = off + 9;
        double mid = off + 7.5;
        triangle(g, PlayerColor.RED, a, a, b, a, mid);   // left
        triangle(g, PlayerColor.GREEN, a, a, a, b, mid); // top
        triangle(g, PlayerColor.YELLOW, a, b, b, b, mid); // right
        triangle(g, PlayerColor.BLUE, b, a, b, b, mid);  // bottom
        g.setColor(Theme.PANEL);
        g.setStroke(new BasicStroke(Math.max(1f, (float) (cs * 0.035))));
        g.draw(new java.awt.geom.Line2D.Double(x(a), y(a), x(mid), y(mid)));
        g.draw(new java.awt.geom.Line2D.Double(x(a), y(b), x(mid), y(mid)));
        g.draw(new java.awt.geom.Line2D.Double(x(b), y(a), x(mid), y(mid)));
        g.draw(new java.awt.geom.Line2D.Double(x(b), y(b), x(mid), y(mid)));
    }

    private void triangle(Graphics2D g, PlayerColor color, double r1, double c1, double r2, double c2, double mid) {
        Path2D p = new Path2D.Double();
        p.moveTo(x(c1), y(r1));
        p.lineTo(x(c2), y(r2));
        p.lineTo(x(mid), y(mid));
        p.closePath();
        g.setPaint(new GradientPaint((float) x(c1), (float) y(r1), Theme.pinwheelLight(color),
                (float) x(mid), (float) y(mid), Theme.color(color)));
        g.fill(p);
    }

    private void drawSquare(Graphics2D g, Board board, Square sq, int off, int n) {
        Cell c = sq.cell();
        double sx = x(c.col());
        double sy = y(c.row());
        int ringDepth = Math.min(Math.min(c.row(), c.col()), Math.min(n - 1 - c.row(), n - 1 - c.col()));
        boolean onRing = ringDepth < off;
        Color fill = switch (sq.type()) {
            case REGULAR, ARROW -> onRing ? (ringDepth % 2 == 0 ? Theme.RING : Theme.mix(Theme.RING, Theme.WHITE, 0.5)) : Theme.TRACK;
            case SAFE -> Theme.SAFE;
            case START -> Theme.light(sq.owner());
            case HOME -> Theme.color(sq.owner());
            case QUESTION -> Theme.color(sq.questionLevel());
            case SURPRISE -> Theme.SURPRISE;
        };
        double inset = Math.max(0.6, cs * Theme.TILE_INSET_SCALE);
        RoundRectangle2D tile = new RoundRectangle2D.Double(sx + inset, sy + inset, cs - 2 * inset, cs - 2 * inset,
                cs * Theme.TILE_RADIUS_SCALE, cs * Theme.TILE_RADIUS_SCALE);
        g.setPaint(new GradientPaint((float) sx, (float) sy, Theme.mix(fill, Theme.WHITE, Theme.TILE_TOP_MIX),
                (float) sx, (float) (sy + cs), fill));
        g.fill(tile);
        g.setColor(Theme.BOARD_LINE);
        g.setStroke(new BasicStroke(Theme.THIN_STROKE));
        g.draw(tile);
        g.setColor(Theme.TILE_HIGHLIGHT);
        g.setStroke(new BasicStroke((float) Math.max(Theme.TILE_HIGHLIGHT_STROKE, cs / Theme.TILE_HIGHLIGHT_SCALE)));
        g.draw(new java.awt.geom.Line2D.Double(sx + inset * 2, sy + inset * 1.6,
                sx + cs - inset * 2, sy + inset * 1.6));
        if (sq.type() == SquareType.HOME) {
            g.setColor(Theme.withAlpha(Theme.light(sq.owner()), Theme.HOME_INNER_ALPHA));
            g.setStroke(new BasicStroke(Theme.THIN_STROKE));
            g.draw(new RoundRectangle2D.Double(sx + inset * 2.4, sy + inset * 2.4, cs - inset * 4.8,
                    cs - inset * 4.8, cs * Theme.TILE_RADIUS_SCALE * 0.65, cs * Theme.TILE_RADIUS_SCALE * 0.65));
        }

        double cx = sx + cs / 2;
        double cy = sy + cs / 2;
        switch (sq.type()) {
            case SAFE -> {
                g.setColor(Theme.PROTECTION_STAR);
                g.fill(star(cx, cy, cs * 0.35, cs * 0.17));
            }
            case START -> {
                glyph(g, "#", cx, cy, Theme.ownerSymbol(sq.owner()));
                cornerLetter(g, sq.owner().displayName().substring(0, 1), sx, sy, Theme.dark(sq.owner()));
            }
            case ARROW -> drawArrow(g, board, sq, cx, cy);
            case QUESTION -> {
                Color mark = Theme.contrastText(Theme.color(sq.questionLevel()));
                glyph(g, "?", cx, cy, mark);
                if (sq.questionLevel() != null) {
                    cornerLetter(g, sq.questionLevel().displayName().substring(0, 1), sx, sy, mark);
                }
            }
            case SURPRISE -> {
                // A single neutral diamond is the documented Surprise marker.
                Path2D marker = new Path2D.Double();
                double r = cs * 0.19;
                marker.moveTo(cx, cy - r);
                marker.lineTo(cx + r, cy);
                marker.lineTo(cx, cy + r);
                marker.lineTo(cx - r, cy);
                marker.closePath();
                g.setColor(Theme.SURPRISE_MARKER);
                g.fill(marker);
            }
            default -> { }
        }
    }

    private void drawArrow(Graphics2D g, Board board, Square sq, double cx, double cy) {
        List<Cell> path = board.path(sq.owner());
        int idx = path.indexOf(sq.cell());
        if (idx < 0 || idx + 1 >= path.size()) {
            return;
        }
        Cell next = path.get(idx + 1);
        double angle = Math.atan2(next.row() - sq.cell().row(), next.col() - sq.cell().col());
        Path2D arrow = new Path2D.Double();
        double s = cs * 0.36;
        arrow.moveTo(-s, -s * 0.22);
        arrow.lineTo(s * 0.15, -s * 0.22);
        arrow.lineTo(s * 0.15, -s * 0.6);
        arrow.lineTo(s, 0);
        arrow.lineTo(s * 0.15, s * 0.6);
        arrow.lineTo(s * 0.15, s * 0.22);
        arrow.lineTo(-s, s * 0.22);
        arrow.closePath();
        AffineTransform t = new AffineTransform();
        t.translate(cx, cy);
        t.rotate(angle);
        g.setColor(Theme.ownerSymbol(sq.owner()));
        g.fill(t.createTransformedShape(arrow));
        g.setColor(Theme.dark(sq.owner()));
        g.draw(t.createTransformedShape(arrow));
    }

    /** Draws ASCII board markers as vector outlines so font emoji and platform glyphs cannot alter them. */
    private void glyph(Graphics2D g, String marker, double cx, double cy, Color color) {
        Font font = Theme.BOARD_SYMBOL.deriveFont((float) (cs * 0.9));
        GlyphVector vector = font.createGlyphVector(g.getFontRenderContext(), marker);
        Shape outline = vector.getOutline();
        java.awt.geom.Rectangle2D bounds = outline.getBounds2D();
        double scale = cs * Theme.SYMBOL_SIZE_SCALE / Math.max(1, bounds.getHeight());
        AffineTransform transform = new AffineTransform();
        transform.translate(cx, cy);
        transform.scale(scale, scale);
        transform.translate(-bounds.getCenterX(), -bounds.getCenterY());
        g.setColor(color);
        g.fill(transform.createTransformedShape(outline));
    }

    /**
     * NFR-08: a small letter in the lower-right corner of a square (R/G/Y/B on start squares, E/M/H on question
     * squares), so the board can be read without telling the colours apart.
     */
    /**
     * SRS NFR-08: colour is never the only cue, so every token carries its colour letter and number
     * (for example "R2") on a small badge.
     */
    /** The text on a token's badge: its colour letter and number, for example "R2" (NFR-08). */
    static String badgeText(com.eduludo.Model.Piece piece) {
        return piece.owner().color().displayName().substring(0, 1) + piece.number();
    }

    private void tokenBadge(Graphics2D g, com.eduludo.Model.Piece piece, double cx, double cy, double radius) {
        String label = badgeText(piece);
        Ellipse2D badge = new Ellipse2D.Double(cx - radius * 1.25, cy - radius, radius * 2.5, radius * 2);
        g.setColor(Theme.dark(piece.owner().color()));
        g.fill(badge);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke((float) Math.max(1, radius / 6)));
        g.draw(badge);
        Font font = Theme.BOARD_SYMBOL.deriveFont((float) (cs * 0.9));
        Shape outline = font.createGlyphVector(g.getFontRenderContext(), label).getOutline();
        java.awt.geom.Rectangle2D b = outline.getBounds2D();
        double scale = Math.min(radius * 1.1 / Math.max(1, b.getHeight()), radius * 2.0 / Math.max(1, b.getWidth()));
        AffineTransform t = new AffineTransform();
        t.translate(cx, cy);
        t.scale(scale, scale);
        t.translate(-b.getCenterX(), -b.getCenterY());
        g.fill(t.createTransformedShape(outline));
    }

    private void cornerLetter(Graphics2D g, String letter, double sx, double sy, Color color) {
        Font font = Theme.BOARD_SYMBOL.deriveFont((float) (cs * 0.9));
        Shape outline = font.createGlyphVector(g.getFontRenderContext(), letter).getOutline();
        java.awt.geom.Rectangle2D bounds = outline.getBounds2D();
        double scale = cs * 0.26 / Math.max(1, bounds.getHeight());
        AffineTransform transform = new AffineTransform();
        transform.translate(sx + cs * 0.80, sy + cs * 0.78);
        transform.scale(scale, scale);
        transform.translate(-bounds.getCenterX(), -bounds.getCenterY());
        g.setColor(color);
        g.fill(transform.createTransformedShape(outline));
    }

    private static Path2D star(double cx, double cy, double outer, double inner) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double px = cx + r * Math.cos(a);
            double py = cy + r * Math.sin(a);
            if (i == 0) {
                p.moveTo(px, py);
            } else {
                p.lineTo(px, py);
            }
        }
        p.closePath();
        return p;
    }

    private void drawPieces(Graphics2D g, Board board) {
        hits.clear();
        Set<Piece> movable = movablePieces();
        Map<Cell, List<Piece>> byCell = new LinkedHashMap<>();
        Map<Piece, Point2D> positions = new HashMap<>();
        Map<Piece, Double> radius = new HashMap<>();
        for (Player player : game.players()) {
            List<Cell> path = board.path(player.color());
            double[] castle = board.castleCenter(player.color());
            for (Piece piece : player.pieces()) {
                Motion motion = motions.get(piece);
                if (motion != null) {
                    positions.put(piece, motion.location(between()));
                    // It grows a little at the top of its flight, as if it came closer to the camera.
                    double t = Math.max(0, motion.frame() + between() - KO_IMPACT) / (KO_LENGTH - KO_IMPACT);
                    radius.put(piece, 0.36 * (1 + 0.45 * Math.sin(Math.min(1, t) * Math.PI)));
                    continue;
                }
                int idx = shown.getOrDefault(piece, piece.position());
                int actual = piece.position();
                if (idx != actual && idx != Piece.IN_CASTLE && actual != Piece.IN_CASTLE) {
                    // Walking: drawn part of the way to the next square, so it glides between the ticks.
                    Cell here = path.get(idx);
                    Cell next = path.get(idx + Integer.signum(actual - idx));
                    double f = ((ticks % STEP_TICKS) + between()) / STEP_TICKS;
                    positions.put(piece, new Point2D.Double(here.col() + 0.5 + (next.col() - here.col()) * f,
                            here.row() + 0.5 + (next.row() - here.row()) * f));
                    radius.put(piece, 0.36);
                } else if (idx == Piece.IN_CASTLE) {
                    double[] slot = CASTLE_SLOTS[piece.number() - 1];
                    positions.put(piece, new Point2D.Double(castle[1] + slot[1], castle[0] + slot[0]));
                } else {
                    byCell.computeIfAbsent(path.get(idx), k -> new ArrayList<>()).add(piece);
                }
            }
        }
        for (Map.Entry<Cell, List<Piece>> e : byCell.entrySet()) {
            List<Piece> list = e.getValue();
            double cx = e.getKey().col() + 0.5;
            double cy = e.getKey().row() + 0.5;
            for (int i = 0; i < list.size(); i++) {
                double dx = 0;
                double dy = 0;
                if (list.size() == 2) {
                    dx = i == 0 ? -0.2 : 0.2;
                } else if (list.size() > 2) {
                    dx = (i % 2 == 0) ? -0.2 : 0.2;
                    dy = (i / 2 == 0) ? -0.2 : 0.2;
                }
                positions.put(list.get(i), new Point2D.Double(cx + dx, cy + dy));
                radius.put(list.get(i), list.size() == 1 ? 0.36 : 0.25);
            }
        }
        // draw in a stable order so the movable pieces are on top
        List<Piece> order = new ArrayList<>(positions.keySet());
        order.sort((a, b) -> Boolean.compare(movable.contains(a), movable.contains(b)));
        order.sort((a, b) -> Boolean.compare(motions.containsKey(a), motions.containsKey(b))); // flying on top
        double glow = 0.5 + 0.5 * Math.sin((pulse + between()) / 30.0 * 2 * Math.PI);
        Map<Piece, Point2D> heads = new IdentityHashMap<>();
        drawImpactBursts(g);
        for (Piece piece : order) {
            Point2D pos = positions.get(piece);
            double r = radius.getOrDefault(piece, 0.42) * cs;
            double px = x(pos.getX());
            double py = y(pos.getY());
            Color base = Theme.playerAccent(piece.owner().color());
            if (movable.contains(piece)) {
                int alpha = (int) (Theme.MOVABLE_GLOW_MIN_ALPHA + Theme.MOVABLE_GLOW_RANGE_ALPHA * glow);
                double gr = r * 1.45;
                Ellipse2D ring = new Ellipse2D.Double(px - gr, py - gr, gr * 2, gr * 2);
                g.setColor(Theme.withAlpha(base, 24 + (int) (22 * glow)));
                g.fill(ring);
                g.setColor(Theme.withAlpha(base, Math.min(255, alpha)));
                g.setStroke(new BasicStroke((float) Math.max(2, cs / 12)));
                g.draw(ring);
            }
            java.awt.Composite oldComposite = g.getComposite();
            if (!movable.contains(piece) && game.phase() == Phase.CHOOSING_MOVE && interactive.getAsBoolean()) {
                g.setComposite(AlphaComposite.SrcOver.derive(Theme.BOARD_DIM_ALPHA));
            }
            PiecePainter.Pose pose = pose(piece, movable.contains(piece));
            if (speaking(piece) != null) {
                // The mouth opens and closes while the piece talks.
                pose = pose.withMouthOpen((ticks / 3) % 2 == 0);
            }
            PiecePainter.draw(g, piece.owner().color(), piece.number(), px, py, r * 2.3, pose);
            tokenBadge(g, piece, px + r * 0.75, py + r * 0.55, r * 0.42);
            g.setComposite(oldComposite);
            hits.add(new Hit(new Ellipse2D.Double(px - r * 1.2, py - r * 1.2, r * 2.4, r * 2.4), piece));
            heads.put(piece, new Point2D.Double(px, py - r * 2.3 * 0.47 + pose.bob() * r * 2.3 * 0.94 / 32));
        }
        drawDizzyStars(g, heads);
        drawSpeech(g, heads);
    }

    /** The comic burst where a piece was hit; drawn behind the pieces so the fighters stand in front of it. */
    private void drawImpactBursts(Graphics2D g) {
        for (Motion m : motions.values()) {
            int f = m.frame();
            if (f > 14) {
                continue;
            }
            double grow = f < 3 ? 0.5 + f / 6.0 : 1 + (f - 3) * 0.02;
            float alpha = (float) Math.max(0, Math.min(1, (15 - f) / 5.0));
            double cx = x(m.from().getX());
            double cy = y(m.from().getY()) - cs * 0.3;
            double outer = cs * 0.95 * grow;
            Graphics2D b = (Graphics2D) g.create();
            b.setComposite(AlphaComposite.SrcOver.derive(alpha));
            b.rotate(f * 0.03, cx, cy);
            Path2D burst = new Path2D.Double();
            for (int i = 0; i < 24; i++) {
                double r = i % 2 == 0 ? outer : outer * 0.62;
                double a = i * Math.PI / 12;
                double px = cx + r * Math.cos(a) * 1.25;
                double py = cy + r * Math.sin(a);
                if (i == 0) {
                    burst.moveTo(px, py);
                } else {
                    burst.lineTo(px, py);
                }
            }
            burst.closePath();
            b.setColor(new Color(0xFFD23F));
            b.fill(burst);
            b.setColor(new Color(0xE63946));
            b.setStroke(new BasicStroke((float) Math.max(2, cs * 0.07), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            b.draw(burst);
            Font font = Theme.BODY_BOLD.deriveFont((float) Math.max(12, cs * 0.5 * grow));
            GlyphVector word = font.createGlyphVector(b.getFontRenderContext(), m.word());
            java.awt.geom.Rectangle2D wb = word.getVisualBounds();
            Shape text = word.getOutline((float) (cx - wb.getCenterX()), (float) (cy - wb.getCenterY()));
            b.setColor(new Color(0x7A1020));
            b.setStroke(new BasicStroke((float) Math.max(2, cs * 0.08), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            b.draw(text);
            b.setColor(Color.WHITE);
            b.fill(text);
            b.dispose();
        }
    }

    /** Stars circling over the heads of pieces that were just knocked out. */
    private void drawDizzyStars(Graphics2D g, Map<Piece, Point2D> heads) {
        for (Map.Entry<Piece, Long> e : dizzyUntil.entrySet()) {
            long left = e.getValue() - ticks;
            Point2D head = heads.get(e.getKey());
            if (left <= 0 || head == null) {
                continue;
            }
            Graphics2D b = (Graphics2D) g.create();
            b.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, left / 8.0)));
            double t = (ticks + between()) * 0.25;
            for (int i = 0; i < 3; i++) {
                double a = t + i * 2 * Math.PI / 3;
                double sx = head.getX() + Math.cos(a) * cs * 0.32;
                double sy = head.getY() - cs * 0.06 + Math.sin(a) * cs * 0.09;
                b.setColor(new Color(0xFFD23F));
                b.fill(star(sx, sy, cs * 0.12, cs * 0.05));
                b.setColor(new Color(0xB8860B));
                b.setStroke(new BasicStroke(1f));
                b.draw(star(sx, sy, cs * 0.12, cs * 0.05));
            }
            b.dispose();
        }
    }

    // ------------------------------------------------------------------ speech bubbles

    /** One line a piece says, shown in a bubble above its head between two animation ticks. */
    private record Speech(Piece piece, String text, long start, long end, boolean castleExit) {
    }

    /** How long a line stays on screen, in animation ticks (50 ms each). */
    private static final int SPEECH_TICKS = 60;
    private static final int SPEECH_GAP_TICKS = 5;
    private static final List<String> CASTLE_EXIT_LINES = List.of("I'm freeeeeeeeee!", "FBI, open up!");

    /**
     * Short jokes. The first piece says the first line, another piece of the same team answers, and when there is
     * a third line the first piece gets the last word.
     */
    private static final String[][] CONVERSATIONS = {
        {"Is it my turn yet?", "Nope. Never."},
        {"Who keeps rolling 1s?", "Not me... maybe me."},
        {"I'm not scared of you!", "You should be.", "...okay, a little scared."},
        {"Nice shirt!", "It's the team colour, genius."},
        {"Roll a 6, please!", "I'm a piece, not a dice."},
        {"I studied Scrum for this!", "Then sprint to the finish!"},
        {"Is MVC a dance move?", "Model, View, Cha-cha-cha!"},
        {"My legs are so tired.", "We moved 3 squares.", "3 BIG squares."},
        {"Watch out, I'm coming!", "Slowly. Very slowly."},
        {"Why am I in a castle?", "Waiting for a 6. Like all of us."},
        {"I want a Double Block!", "With extra cheese?"},
        {"git push me forward!", "Merge conflict!", "git push --force!"},
        {"Did you get that question?", "I guessed C. Always C."},
        {"I see a ? square...", "Hope you did your homework!", "The dog ate it."},
        {"Is this square safe?", "Nothing is safe here."},
        {"Let's be friends!", "Until I capture you.", "Fair enough."},
        {"Hello, World!", "Wrong language, buddy."},
        {"I'm the fastest piece!", "Says the one in the castle."},
        {"Is there a bug on the board?", "It's a feature!"},
        {"Who designed this board?", "A team of 4 tired students."},
        {"Did you write the tests?", "143 of them. All green!"},
        {"I'm going home first!", "In your dreams."},
        {"Can we skip the questions?", "Not in this class!"},
        {"Agile means I move fast!", "Agile means you change plans."},
        {"Knock knock.", "Who's there?", "A 6. Just kidding, it's a 2."},
        {"What's your favourite pattern?", "Singleton. I work alone.", "That explains a lot."},
        {"Do you believe in luck?", "I believe in Ultra Boost dice."},
        {"I think I'm lost.", "We walk in a square. In circles."},
        {"Why so blocky?", "I was made in a sprint review."},
        {"Can I copy your answers?", "That's not Pair Programming!"},
        {"Did you see that roll?!", "My grandma rolls better."},
        {"Teach me how to win!", "Step 1: don't get captured.", "Wow. Genius."},
        {"Can we be a Double Block?", "Only if you stop dancing."},
        {"I'm the Observer pattern.", "So you just watch us play?", "Exactly. And judge."},
        {"Is that a surprise square?", "Surprise! It's homework!"},
        {"Why do you keep jumping?", "Too much coffee.", "Same."},
        {"My code compiles!", "First try? Suspicious."},
        {"I'll capture you next turn!", "Write it in the backlog."},
        {"Did you push your code?", "Define 'push'.", "Oh no."},
        {"Hey, stop looking at me!", "I'm looking at the dice."},
        {"How's the sprint going?", "We're in the Daily Stand-up.", "We're always standing!"},
        {"I need a vacation.", "You were in the castle all game!"},
        {"What's 6 + 6?", "Two extra turns!", "And the third 6 is cancelled."},
        {"Want to hear a joke?", "Is it about my last roll?", "...yes."},
        {"I have a plan!", "Is it 'roll the dice'?", "...it's a good plan."},
        {"QA says I'm buggy.", "QA says that about everyone."},
        {"Race you home!", "You have 0 pieces out.", "Details!"},
        {"Who ate my snacks?", "The Factory made new ones."},
    };
    private static final String[] SOLO = {
        "Hmm...", "Zzz...", "Beep boop.", "I love this game!", "Who's hungry?", "Are we there yet?",
        "I'm so ready!", "Feeling lucky!", "Do a little dance!", "Nobody touch me.", "*whistles*",
        "I forgot why I'm here.", "Is it Friday yet?", "I could use a snack.", "Must... reach... home.",
        "Don't roll a 1. Don't roll a 1.", "I'm not lazy, I'm resting.", "Is anyone else dizzy?",
        "Ctrl+Z my last move, please.", "Note to self: avoid red.", "I should have studied QA.",
        "Wheee!", "Today is my lucky day!", "Did someone say pizza?", "I'm a 10x piece.",
    };
    private static final String[] PICK_ME = {
        "Pick me! Pick me!", "Me! Choose me!", "I'm the one!", "Ooh, me please!", "Send me in, coach!",
        "I'm ready, boss!", "Not them, ME!",
    };
    private static final String[] CAPTURED = {
        "Nooo! Not again!", "I'll be back!", "Unfair!!", "Ouch!", "Back to the castle...", "Revenge is coming!",
        "I was SO close!", "Ugh, rage quit!", "That was a bug!", "Tell my team I tried.",
    };
    /** What a piece shouts the moment it is hit. */
    private static final String[] OUCH = {
        "OOF!", "OUCH!", "AAAH!", "NOOO!", "WAAA!", "Mommy!", "Not the face!",
    };
    /** Trash talk after a capture: the attacker, the knocked-out piece answers, the attacker finishes it. */
    private static final String[][] TRASH_TALK = {
        {"Sit down!", "I tripped!", "Sure you did."},
        {"Back to the castle, rookie!", "Lucky roll!", "Skill, baby. Skill."},
        {"Who's next?", "You'll pay for this!", "Put it in the backlog."},
        {"That's what you get!", "I wasn't ready!", "Nobody is ever ready."},
        {"Too slow, turtle!", "I was resting!", "Rest in the castle then."},
        {"Ctrl+Alt+DELETE!", "Ctrl+Z! Ctrl+Z!", "There's no undo in Ludo."},
        {"Knock knock!", "Who's there?", "Not you anymore!"},
        {"Found the bug: it was you!", "Rude!!", "QA approved it."},
        {"Thanks for the free square!", "It wasn't free!", "Looked free to me."},
        {"You call that defence?", "I call it a nap.", "Enjoy your long nap."},
        {"Should've rolled a 6!", "I'll be back!", "I'll be waiting."},
        {"This is MY square now!", "We share the board!", "Not anymore."},
        {"Free flying lessons today!", "AAAAAH!", "You're welcome."},
        {"Garbage collected!", "I'm not garbage!", "The JVM disagrees."},
        {"404: defence not found.", "That's not funny!", "It's a little funny."},
        {"Merge conflict resolved!", "By deleting me?!", "Cleanest fix ever."},
        {"Get out of my lane!", "There are no lanes!", "There are now."},
        {"Have a nice trip!", "See you next fall?", "...okay, that was good."},
        {"And STAY down!", "I'm in a castle!", "Then stay in the castle!"},
        {"Did that hurt?", "Only my pride.", "Good. Pride is heavy."},
        {"Sorry, not sorry!", "You're not sorry at all!", "That's what I said."},
        {"Bye bye, sweetie!", "This means war!", "War? You lost the battle."},
    };
    private static final String[] COMFORT = {
        "We'll avenge you!", "Noooo, buddy!", "Rest well, friend.", "I'll get them for you!", "F in the chat.",
    };
    private static final String[] FINISHED = {
        "I made it home!", "Victory dance!", "Bye bye, slowpokes!", "Champion!", "Home sweet home!",
        "Mom, I did it!", "Easy. Too easy.",
    };

    /** Every line a piece can say (each needs a recording). */
    static Set<String> allLines() {
        Set<String> lines = new java.util.LinkedHashSet<>(CASTLE_EXIT_LINES);
        for (String[][] talks : List.of(CONVERSATIONS, TRASH_TALK)) {
            for (String[] talk : talks) {
                lines.addAll(List.of(talk));
            }
        }
        for (String[] group : List.of(SOLO, PICK_ME, CAPTURED, OUCH, COMFORT, FINISHED)) {
            lines.addAll(List.of(group));
        }
        return lines;
    }

    private String pick(String[] lines) {
        return lines[chatter.nextInt(lines.length)];
    }

    /** Makes a piece say a line after {@code delay} ticks, replacing whatever it would say at the same time. */
    private void say(Piece piece, String text, int delay) {
        say(piece, text, delay, SPEECH_TICKS);
    }

    private void say(Piece piece, String text, int delay, int length) {
        if (!isActiveSpeaker(piece)) {
            return;
        }
        long start = ticks + delay;
        long end = start + length;
        pendingSpeeches.removeIf(s -> !s.castleExit() && s.piece() == piece && s.start() < end && start < s.end());
        pendingSpeeches.add(new Speech(piece, text, start, end, false));
    }

    private boolean isActiveSpeaker(Piece piece) {
        return game.phase() != Phase.GAME_OVER && piece.owner() == game.currentPlayer();
    }

    private boolean canSpeak(Speech speech) {
        return speech.castleExit() || isActiveSpeaker(speech.piece());
    }

    private void advanceSpeech() {
        pendingSpeeches.removeIf(speech -> !canSpeak(speech));
        if (currentSpeech != null && ticks >= currentSpeech.end() && !isSpeechPlaying()) {
            currentSpeech = null;
            currentPlayback = null;
            nextSpeech = ticks + SPEECH_GAP_TICKS;
        }
        if (currentSpeech != null || ticks < nextSpeech) {
            return;
        }
        Speech next = pendingSpeeches.stream()
                .filter(speech -> speech.start() <= ticks)
                .min(Comparator.comparing((Speech speech) -> !speech.castleExit()).thenComparingLong(Speech::start))
                .orElse(null);
        if (next == null) {
            return;
        }
        pendingSpeeches.remove(next);
        currentSpeech = new Speech(next.piece(), next.text(), ticks, ticks + next.end() - next.start(),
                next.castleExit());
        if (isShowing()) {
            currentPlayback = speechAudio.play(currentSpeech.text(), currentSpeech.piece().owner().color());
        }
    }

    private boolean isSpeechPlaying() {
        return currentPlayback != null && !currentPlayback.isDone();
    }

    /** The line a piece is saying right now, or null. */
    private Speech speaking(Piece piece) {
        return currentSpeech != null && currentSpeech.piece() == piece ? currentSpeech : null;
    }

    /** The opponent piece standing on {@code cell} now, which is the one that captured {@code victim}; or null. */
    private Piece attackerOn(Piece victim, Cell cell) {
        for (Player player : game.players()) {
            if (player == victim.owner()) {
                continue;
            }
            for (Piece other : player.pieces()) {
                int at = other.position();
                if (at >= 0 && !other.isFinished() && game.board().path(player.color()).get(at).equals(cell)) {
                    return other;
                }
            }
        }
        return null;
    }

    /**
     * Schedules capture reactions. Only pieces on the active team can say their lines.
     */
    private void reactToCapture(Piece victim, Piece attacker) {
        if (attacker == null) {
            say(victim, pick(CAPTURED), 0);
        } else {
            say(victim, pick(OUCH), 0, KO_LENGTH - 2);
            String[] talk = TRASH_TALK[chatter.nextInt(TRASH_TALK.length)];
            say(attacker, talk[0], 3);
            say(victim, talk[1], KO_LENGTH + 4);
            say(attacker, talk[2], KO_LENGTH + 4 + SPEECH_TICKS * 2 / 3);
        }
        List<Piece> team = new ArrayList<>(victim.owner().pieces());
        team.remove(victim);
        if (!team.isEmpty()) {
            say(team.get(chatter.nextInt(team.size())), pick(COMFORT), KO_LENGTH + 4 + SPEECH_TICKS * 4 / 3);
        }
        nextChat = Math.max(nextChat, ticks + KO_LENGTH + SPEECH_TICKS * 3);
    }

    /** Every few seconds two pieces have a little chat, or one piece mumbles to itself. */
    private void chat() {
        Set<Piece> movable = movablePieces();
        boolean startedChoosing = !movable.isEmpty() && !choosing;
        choosing = !movable.isEmpty();
        if (ticks < nextChat || ticks < nextSpeech || currentSpeech != null || !pendingSpeeches.isEmpty()
                || game.phase() == Phase.GAME_OVER) {
            return;
        }
        nextChat = ticks + 140 + chatter.nextInt(120);
        if (startedChoosing && chatter.nextInt(3) == 0) {
            List<Piece> list = new ArrayList<>(movable);
            say(list.get(chatter.nextInt(list.size())), pick(PICK_ME), 0);
            return;
        }
        List<Piece> team = game.currentPlayer().pieces();
        Piece first = team.get(chatter.nextInt(team.size()));
        List<Piece> others = new ArrayList<>(team);
        others.remove(first);
        if (others.isEmpty() || chatter.nextInt(4) == 0) {
            say(first, pick(SOLO), 0);
            return;
        }
        String[] joke = CONVERSATIONS[chatter.nextInt(CONVERSATIONS.length)];
        Piece second = others.get(chatter.nextInt(others.size()));
        for (int i = 0; i < joke.length; i++) {
            say(i % 2 == 0 ? first : second, joke[i], i * SPEECH_TICKS * 2 / 3);
        }
        nextChat += (joke.length - 2) * SPEECH_TICKS;
    }

    private void drawSpeech(Graphics2D g, Map<Piece, Point2D> heads) {
        Speech s = currentSpeech;
        if (s == null) {
            return;
        }
        Point2D head = heads.get(s.piece());
        if (head == null) {
            return;
        }
        float size = (float) Math.max(11, Math.min(17, cs * 0.36));
        Font font = Theme.BODY_BOLD.deriveFont(size);
        java.awt.FontMetrics fm = g.getFontMetrics(font);
        long age = ticks - s.start();
        long left = s.end() - ticks;
        // Pop in with a small overshoot, fade out at the end.
        double pop = age < 5 ? 0.4 + 0.75 * Math.sin(age / 5.0 * Math.PI / 2) - 0.15 * age / 5.0 : 1;
        float alpha = isSpeechPlaying() ? 1f : (float) Math.max(0, Math.min(1, left / 5.0));

        double pad = size * 0.55;
        double w = fm.stringWidth(s.text()) + pad * 2;
        double h = fm.getAscent() + fm.getDescent() + pad;
        double tail = size * 0.55;
        double tipX = head.getX();
        double tipY = head.getY() - cs * 0.05;
        double bx = Math.max(4, Math.min(getWidth() - w - 4, tipX - w / 2));
        double by = Math.max(4, tipY - tail - h);

        Graphics2D b = (Graphics2D) g.create();
        b.setComposite(AlphaComposite.SrcOver.derive(alpha));
        b.translate(tipX, tipY);
        b.scale(pop, pop);
        b.translate(-tipX, -tipY);
        Color edge = Theme.playerAccent(s.piece().owner().color());
        RoundRectangle2D bubble = new RoundRectangle2D.Double(bx, by, w, h, h * 0.8, h * 0.8);
        Path2D pointer = new Path2D.Double();
        double px = Math.max(bx + h * 0.4, Math.min(bx + w - h * 0.4, tipX));
        pointer.moveTo(px - tail * 0.55, by + h - 1);
        pointer.lineTo(tipX, tipY);
        pointer.lineTo(px + tail * 0.55, by + h - 1);
        pointer.closePath();
        java.awt.geom.Area shape = new java.awt.geom.Area(bubble);
        shape.add(new java.awt.geom.Area(pointer));
        b.setColor(Theme.withAlpha(Theme.SHADOW, 0x40));
        b.fill(AffineTransform.getTranslateInstance(1.5, 2.5).createTransformedShape(shape));
        b.setColor(Theme.PANEL);
        b.fill(shape);
        b.setColor(edge);
        b.setStroke(new BasicStroke(Math.max(1.5f, size * 0.13f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        b.draw(shape);
        b.setFont(font);
        b.setColor(Theme.TEXT);
        b.drawString(s.text(), (float) (bx + pad), (float) (by + pad / 2 + fm.getAscent()));
        b.dispose();
    }

    // ------------------------------------------------------------------ piece body language

    /** How long, in seconds, a waiting piece goes between two little actions. */
    private static final double ACTION_EVERY = 5.0;
    /** How long one of those actions lasts. */
    private static final double ACTION_LENGTH = 1.8;
    private static final int ACTIONS = 9;

    /**
     * Chooses what a piece is doing this frame: walking while it glides, jumping while it can be picked,
     * celebrating once it is home, and otherwise breathing, blinking, looking around and now and then
     * waving, hopping, stretching, dancing, doing jumping jacks, spinning round, nodding, cheering or
     * peeking around. Every piece has its own rhythm so they never move in step.
     * Distances are in character pixels; the character is 32 of them tall.
     */
    private PiecePainter.Pose pose(Piece piece, boolean movable) {
        double t = (ticks + between()) * TICK_MS / 1000.0;
        int seed = piece.owner().color().ordinal() * 4 + piece.number();
        double phase = seed * 1.7;

        Motion knockout = motions.get(piece);
        if (knockout != null) {
            int f = knockout.frame();
            if (f < KO_IMPACT) {
                // Reeling from the hit: squashed, head snapped back, arms flung up.
                double k = f / (double) KO_IMPACT;
                return new PiecePainter.Pose(0, 0.82 + 0.18 * k, 2.6, 2.2, 0.3, 0.3, 0, 0, 0, 0,
                        -0.35 * (1 - k), 0, 1, false, -0.25 * (1 - k), true);
            }
            // Tumbling through the air, arms and legs everywhere.
            double flail = Math.sin(f * 1.3);
            return new PiecePainter.Pose(0, 1, 2.2 + flail * 0.6, 2.2 - flail * 0.6, 0.4 + flail * 0.2,
                    0.4 - flail * 0.2, 0, 0, 0, 0, 0, 0, 1, false, (f - KO_IMPACT) * 0.55, true);
        }
        if (piece.isInCastle() && shown.getOrDefault(piece, Piece.IN_CASTLE) != Piece.IN_CASTLE) {
            // Captured, but the attacker is still on its way: shaking with fear.
            double shiver = Math.sin(t * 40);
            return new PiecePainter.Pose(0, 0.95, 0.9, 0.9, -0.05, -0.05, 0, 0, 0, shiver, shiver * 0.05, 0.6,
                    1, true);
        }
        long punch = punchUntil.getOrDefault(piece, 0L) - ticks;
        if (punch > 0) {
            // The attacker's punch: a quick jab, then a victory fist.
            double k = 1 - punch / (double) PUNCH_TICKS;
            double jab = k < 0.35 ? Math.sin(k / 0.35 * Math.PI) : 0;
            return new PiecePainter.Pose(-(k < 0.35 ? 0 : Math.sin((k - 0.35) / 0.65 * Math.PI) * 4), 1 + 0.05 * jab,
                    0.2, 1.5 + jab * 0.2 + (k >= 0.35 ? 1.0 : 0), 0.15 * jab, 0, 0, 0, 0, 1, 0.15 * jab, 0, 1, true,
                    0.12 * jab, false);
        }
        long dizzy = dizzyUntil.getOrDefault(piece, 0L) - ticks;
        if (dizzy > 0) {
            // Just landed in the castle: a bounce, then wobbling, seeing stars.
            double since = DIZZY_TICKS - dizzy;
            double bounce = since < 6 ? Math.sin(since / 6 * Math.PI) * 3 : 0;
            double squash = since < 2 ? 0.8 : 1;
            double wobble = Math.sin(t * 6) * 0.18;
            return new PiecePainter.Pose(-bounce, squash, 0.5 + wobble, 0.5 - wobble, 0.1, 0.1, 0, 0, 0, 0,
                    wobble, 0.4, 1, false, wobble * 0.6, true);
        }

        boolean walking = shown.getOrDefault(piece, piece.position()) != piece.position();
        if (walking) {
            // Arms and legs swing forwards and backwards, the body bobs with every step.
            double step = Math.sin(t * 16 + phase);
            return new PiecePainter.Pose(-Math.abs(step) * 1.2, 1, 0.12, 0.12, 0, 0,
                    Math.max(0, step) * 1.5, Math.max(0, -step) * 1.5, 0, 0, step * 0.05, 0, 1, false, 0, false,
                    step * 0.7);
        }
        if (piece.isFinished()) {
            double hop = Math.abs(Math.sin(t * 5 + phase));
            double sway = Math.sin(t * 10 + phase) * 0.3;
            return new PiecePainter.Pose(-hop * 4, 1 + 0.05 * (hop - 0.5), 2.6 + sway, 2.6 - sway,
                    0.2 * hop, 0.2 * hop, 0, 0, blink(t, seed), 0, sway * 0.3, 0, 1, true);
        }
        if (movable) {
            // "Pick me!": bouncing with both arms waving.
            double hop = Math.abs(Math.sin(t * 8 + phase));
            double squash = hop < 0.25 ? 0.90 + hop * 0.4 : 1 + 0.06 * hop;
            double wave = Math.sin(t * 14 + phase) * 0.4;
            return new PiecePainter.Pose(-hop * 5, squash, 2.5 + wave, 2.5 - wave, 0.1 * hop, 0.1 * hop,
                    0, 0, 0, Math.sin(t * 2 + phase), 0, 0, 1, true);
        }

        double breath = 1 + 0.03 * Math.sin(t * 2.4 + phase);
        double sway = 0.06 + 0.04 * Math.sin(t * 2.4 + phase);
        double look = Math.max(-1, Math.min(1, 1.8 * Math.sin(t * 0.6 + phase)));
        double cycle = t + seed * 0.9;
        double u = cycle % ACTION_EVERY;
        if (u < ACTION_LENGTH) {
            int action = Math.floorMod((int) (cycle / ACTION_EVERY) * 5 + seed * 3, ACTIONS);
            double k = u / ACTION_LENGTH;
            double ease = Math.sin(k * Math.PI);
            double blink = blink(t, seed);
            switch (action) {
                case 0 -> { // wave hello
                    return new PiecePainter.Pose(0, breath, sway, ease * (2.4 + 0.45 * Math.sin(u * 16)), 0, 0,
                            0, 0, blink, 0.8, 0.12 * ease, 0, 1, true);
                }
                case 1 -> { // a little hop on the spot, crouching first
                    double jump = k < 0.25 ? 0 : Math.sin((k - 0.25) / 0.75 * Math.PI);
                    double crouch = k < 0.25 ? 1 - 0.12 * Math.sin(k / 0.25 * Math.PI) : 1 + 0.06 * jump;
                    return new PiecePainter.Pose(-jump * 6, crouch, jump * 1.2, jump * 1.2, 0.1 * jump, 0.1 * jump,
                            0, 0, 0, 0, 0, 0, 1, jump > 0.3);
                }
                case 2 -> { // stretch and yawn
                    return new PiecePainter.Pose(0, 1 + 0.08 * ease, ease * 2.9, ease * 2.9, 0, 0,
                            0, 0, ease, 0, 0, 0, 1, ease > 0.5);
                }
                case 3 -> { // a small dance
                    double beat = Math.sin(u * 10);
                    return new PiecePainter.Pose(-Math.abs(beat) * 1.5 * ease, breath, ease * (1.0 + beat * 0.7),
                            ease * (1.0 - beat * 0.7), 0, 0, Math.max(0, beat) * 2 * ease,
                            Math.max(0, -beat) * 2 * ease, blink, beat, 0.2 * beat * ease, 0, 1, true);
                }
                case 4 -> { // jumping jacks
                    double jack = Math.abs(Math.sin(k * 3 * Math.PI));
                    return new PiecePainter.Pose(-jack * 3, 1, sway + jack * 2.6, sway + jack * 2.6,
                            jack * 0.35, jack * 0.35, 0, 0, 0, 0, 0, 0, 1, true);
                }
                case 5 -> { // spin round once, all the way
                    double spin = k * k * (3 - 2 * k);
                    return new PiecePainter.Pose(-ease * 2, breath, sway + ease * 0.6, sway + ease * 0.6, 0, 0,
                            0, 0, 0, 0, 0, 0, 1 - 4 * spin, true);
                }
                case 6 -> { // nod "yes" a few times
                    double nod = Math.max(0, Math.sin(u * 12)) * 1.2 * ease;
                    return new PiecePainter.Pose(0, breath, sway, sway, 0, 0, 0, 0, blink, 0, 0, nod, 1, false);
                }
                case 7 -> { // cheer with one fist pumping
                    double pump = 2.3 + 0.5 * Math.sin(u * 14);
                    return new PiecePainter.Pose(-ease * 1.5, breath, ease * pump, sway, 0, 0, 0, 0,
                            blink, -0.5, -0.1 * ease, 0, 1, true);
                }
                default -> { // peek left and right with a tilt of the head
                    double side = Math.sin(k * 2 * Math.PI);
                    return new PiecePainter.Pose(0, breath, sway, sway, 0, 0, 0, 0, blink, side * 1.5,
                            side * 0.2, 0, 1, false);
                }
            }
        }
        return new PiecePainter.Pose(0, breath, sway, sway, 0, 0, 0, 0, blink(t, seed), look, 0, 0, 1, false);
    }

    /** Eyes close briefly every few seconds, at a different moment for every piece. */
    private static double blink(double t, int seed) {
        double every = 3.0 + (seed % 5) * 0.45;
        double u = (t + seed * 0.37) % every;
        return u < 0.15 ? Math.sin(u / 0.15 * Math.PI) : 0;
    }
}
