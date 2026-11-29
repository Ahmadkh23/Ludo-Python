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
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private double cs;
    private double ox;
    private double oy;

    private record Hit(Ellipse2D shape, Piece piece) {
    }

    private record Motion(Point2D from, Point2D to, int frame) {
        Point2D location() {
            double t = Math.min(1, frame / 4.0);
            return new Point2D.Double(from.getX() + (to.getX() - from.getX()) * t,
                    from.getY() + (to.getY() - from.getY()) * t);
        }
    }

    public BoardCanvas() {
        setPreferredSize(new Dimension(760, 760));
        setMinimumSize(new Dimension(1, 1));
        animator = new Timer(50, e -> tick());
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
        if (game != null) {
            for (Player p : game.players()) {
                for (Piece piece : p.pieces()) {
                    shown.put(piece, piece.position());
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
    }

    private void tick() {
        pulse = (pulse + 1) % 30;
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
                Motion motion = motions.get(e.getKey());
                if (motion == null) {
                    List<Cell> path = game.board().path(e.getKey().owner().color());
                    Cell cell = path.get(s);
                    double[] castle = game.board().castleCenter(e.getKey().owner().color());
                    double[] slot = CASTLE_SLOTS[e.getKey().number() - 1];
                    motion = new Motion(new Point2D.Double(cell.col() + 0.5, cell.row() + 0.5),
                            new Point2D.Double(castle[1] + slot[1], castle[0] + slot[0]), 0);
                }
                if (motion.frame() >= 3) {
                    e.setValue(actual);
                    motions.remove(e.getKey());
                } else {
                    motions.put(e.getKey(), new Motion(motion.from(), motion.to(), motion.frame() + 1));
                }
            } else if (s == Piece.IN_CASTLE || actual == Piece.IN_CASTLE) {
                e.setValue(actual); // entering or being captured: jump
            } else {
                e.setValue(s + Integer.signum(actual - s));
            }
        }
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
        Theme.paintTabletop(g, this);
        if (game == null) {
            g.dispose();
            return;
        }
        Board board = game.board();
        int n = board.size();
        double side = Math.max(1, Math.min(getWidth(), getHeight()) - 2.0 * Theme.BOARD_MARGIN);
        cs = side / n;
        ox = (getWidth() - cs * n) / 2.0;
        oy = (getHeight() - cs * n) / 2.0;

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
        drawPieces(g, board);
        g.dispose();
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
        boolean active = game != null && game.currentPlayer().color() == color && game.phase() != Phase.GAME_OVER;
        RoundRectangle2D castle = new RoundRectangle2D.Double(x(c0), y(r0), 6 * cs, 6 * cs,
                Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
        if (active) {
            int alpha = (int) (Theme.CASTLE_GLOW_OPACITY * (0.65 + 0.35 * Math.sin(pulse * Math.PI / 15.0)));
            g.setColor(Theme.withAlpha(Theme.playerAccent(color), alpha));
            g.fill(new RoundRectangle2D.Double(x(c0 - 0.12), y(r0 - 0.12), 6.24 * cs, 6.24 * cs,
                    Theme.RADIUS_LARGE, Theme.RADIUS_LARGE));
        }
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
            }
            case ARROW -> drawArrow(g, board, sq, cx, cy);
            case QUESTION -> {
                glyph(g, "?", cx, cy, Theme.PANEL);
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
                    positions.put(piece, motion.location());
                    radius.put(piece, 0.36);
                    continue;
                }
                int idx = shown.getOrDefault(piece, piece.position());
                if (idx == Piece.IN_CASTLE) {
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
        double glow = 0.5 + 0.5 * Math.sin(pulse / 30.0 * 2 * Math.PI);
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
            PiecePainter.draw(g, piece.owner().color(), px, py, r * 2.0);
            g.setComposite(oldComposite);
            hits.add(new Hit(new Ellipse2D.Double(px - r * 1.2, py - r * 1.2, r * 2.4, r * 2.4), piece));
        }
    }

}

