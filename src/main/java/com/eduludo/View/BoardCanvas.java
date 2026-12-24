package com.eduludo.View;

import com.eduludo.Model.Board;
import com.eduludo.Model.Cell;
import com.eduludo.Model.Game;
import com.eduludo.Model.MoveOption;
import com.eduludo.Model.Phase;
import com.eduludo.Model.Piece;
import com.eduludo.Model.Player;
import com.eduludo.Model.PlayerColor;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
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
 * Draws the board and the pieces (the board part of the View). The board is a 3D picture ({@link BoardScene}) with the
 * big python beside it ({@link BoardPython}). The pieces are little snakes that glide over the squares to their new
 * position ({@link SnakeWay}). The pieces the player may move are highlighted and can be clicked.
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
    private final transient Map<Piece, Glide> glides = new IdentityHashMap<>();
    private final transient List<Glow> glows = new ArrayList<>();
    private final transient Map<String, java.awt.image.BufferedImage> badges = new HashMap<>();
    private transient java.awt.image.BufferedImage castleGlow;
    private transient List<Object> castleGlowKey;
    private final transient BoardPython python = new BoardPython();
    private long lastFrame;
    /** Frames drawn since the last animation tick (0 to SUBFRAMES - 1); used to draw between two ticks. */
    private int sub;
    /** The board without the pieces, drawn once and reused while nothing on it changes. */
    private transient java.awt.image.BufferedImage boardImage;
    private transient List<Object> boardImageKey;
    private transient java.awt.image.BufferedImage scenePicture;
    private transient List<Object> scenePictureKey;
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
    private int chats;
    private long nextMoveLine;
    /** Average width of a square in the drawing. */
    private double cs;
    /** Size of a scene unit in the drawing, and where the scene begins. */
    private double k = 1;
    private double ox;
    private double oy;

    private record Hit(Ellipse2D shape, Piece piece) {
    }

    /** One step of the game animation: speech and knockouts advance one frame. */
    private static final int TICK_MS = 50;
    /**
     * Squares per second of a moving snake (SRS FR-4.6: 4 to 8 squares per second).
     */
    static final double SQUARES_PER_SECOND = SnakeWay.SQUARES_PER_SECOND;
    /** Frames drawn per tick: the screen is redrawn about 60 times a second, so everything glides. */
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

    /** A snake on its way; {@code from} and {@code to} are places on its path. */
    private static final class Glide {
        private final int from;
        private final int to;
        private final SnakeWay way;
        private double seconds;
        private int reached;
        private double look = Double.NaN;

        private Glide(int from, int to, SnakeWay way) {
            this.from = from;
            this.to = to;
            this.way = way;
        }
    }

    /** Time from the castle to the start square, without the soft start and stop. */
    private static final double CASTLE_EXIT_SECONDS = 0.3;

    /** A square lights up for a moment when a snake passes. */
    private record Glow(Cell cell, PlayerColor colour, long start) {
    }

    public BoardCanvas() {
        setOpaque(true);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                playPython();
            }
        });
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
        glides.clear();
        glows.clear();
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
        nextMoveLine = 0;
        choosing = false;
        playPython();
        if (game != null) {
            boolean fresh = game.players().stream().flatMap(p -> p.pieces().stream()).allMatch(Piece::isInCastle);
            pythonSays(fresh ? SnakeLines.PYTHON_WELCOME : SnakeLines.PYTHON_WELCOME_BACK, 12);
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

    /** The film of the big python only runs while a game is on the screen. */
    private void playPython() {
        if (game != null && isShowing()) {
            python.start();
        } else {
            python.stop();
        }
    }

    public void setOnPieceClicked(Consumer<Piece> onPieceClicked) {
        this.onPieceClicked = onPieceClicked;
    }

    /** Whether the human at the table may click pieces right now. */
    public void setInteractive(BooleanSupplier interactive) {
        this.interactive = interactive;
    }

    /** True while at least one piece is still on its way. */
    public boolean isAnimating() {
        if (game == null) {
            return false;
        }
        // the game goes on when the head of a snake arrives; its tail may still be on the way
        if (!motions.isEmpty() || glides.values().stream().anyMatch(g -> g.seconds < g.way.seconds())) {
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
        python.stop();
    }

    @Override
    public void removeNotify() {
        speechAudio.stop();
        python.stop();
        super.removeNotify();
    }

    private boolean odd;

    /** Called about 60 times a second: every SUBFRAMES-th frame is a game animation tick. */
    private void frame() {
        long now = System.nanoTime();
        double seconds = Math.min(0.06, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (game != null) {
            glide(seconds);
        }
        if (++sub >= SUBFRAMES) {
            sub = 0;
            tick();
        }
        // 60 pictures a second while something moves over the board; for breathing and talking 30 are enough
        odd = !odd;
        if (odd || !glides.isEmpty() || !motions.isEmpty()) {
            repaint();
        }
    }

    /** How far the drawing is between the last tick and the next one, 0 to 1. */
    private double between() {
        return sub / (double) SUBFRAMES;
    }

    /** Moves every snake that is on its way; the time is measured, so the speed is even on a busy computer too. */
    private void glide(double seconds) {
        glides.entrySet().removeIf(e -> {
            Piece piece = e.getKey();
            Glide g = e.getValue();
            if (piece.position() != g.to) {
                return true; // the game moved it somewhere else
            }
            g.seconds += seconds;
            int reached = g.way.reached(g.way.head(g.seconds));
            while (g.reached < reached) {
                g.reached++;
                if (g.from != Piece.IN_CASTLE) {
                    int index = g.from + Integer.signum(g.to - g.from) * g.reached;
                    shown.put(piece, index);
                    glows.add(new Glow(game.board().path(piece.owner().color()).get(index), piece.owner().color(), ticks));
                }
            }
            if (g.seconds >= g.way.seconds()) {
                shown.put(piece, g.to);
            }
            return g.seconds >= g.way.allSeconds();
        });
    }

    private void startGlide(Piece piece, int from, int to) {
        Board board = game.board();
        List<Cell> path = board.path(piece.owner().color());
        double size = BoardScene.BOARD_WIDTH / board.size() / 56.8;
        List<double[]> points = new ArrayList<>();
        if (from == Piece.IN_CASTLE) {
            points.add(units(castlePlace(piece), size));
            points.add(units(middle(path.get(to)), size));
        } else {
            int step = Integer.signum(to - from);
            for (int i = from; ; i += step) {
                points.add(units(middle(path.get(i)), size));
                if (i == to) {
                    break;
                }
            }
        }
        double speed = SnakeWay.unitsPerSecond();
        if (from == Piece.IN_CASTLE) { // a quick jump out of the castle, so nobody waits for the next roll
            speed = Math.hypot(points.get(1)[0] - points.get(0)[0], points.get(1)[1] - points.get(0)[1]) / CASTLE_EXIT_SECONDS;
        }
        glides.put(piece, new Glide(from, to, new SnakeWay(points, speed, AffineTransform.getScaleInstance(size, size))));
    }

    private double[] units(Point2D place, double size) {
        Point2D p = BoardScene.at(place.getX(), place.getY(), game.board().size());
        return new double[] {p.getX() / size, p.getY() / size};
    }

    private static Point2D middle(Cell cell) {
        return new Point2D.Double(cell.col() + 0.5, cell.row() + 0.5);
    }

    private Point2D castlePlace(Piece piece) {
        double[] castle = game.board().castleCenter(piece.owner().color());
        double[] slot = CASTLE_SLOTS[piece.number() - 1];
        return new Point2D.Double(castle[1] + slot[1] * 0.92, castle[0] + slot[0] * 0.92);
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
                    glides.remove(victim);
                    motion = new Motion(middle(cell), castlePlace(victim), 0, pick(KO_WORDS));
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
            } else if (!glides.containsKey(e.getKey())) {
                if (s == Piece.IN_CASTLE) {
                    // The exit line belongs to the move, even if playback waits for another bubble.
                    String line = nextCastleExitLine < CASTLE_EXIT_LINES.size() ? CASTLE_EXIT_LINES.get(nextCastleExitLine)
                            : teamLine(e.getKey(), SnakeLines.When.OUT);
                    nextCastleExitLine = (nextCastleExitLine + 1) % (CASTLE_EXIT_LINES.size() + 1);
                    pendingSpeeches.add(new Speech(e.getKey(), line, ticks, ticks + SPEECH_TICKS, true));
                } else if (ticks >= nextMoveLine && chatter.nextInt(100) < 60) {
                    nextMoveLine = ticks + 70;
                    say(e.getKey(), teamLine(e.getKey(), SnakeLines.When.MOVE), 0);
                }
                startGlide(e.getKey(), s, actual);
            }
            if (e.getKey().isFinished() && e.getValue() == actual && cheered.add(e.getKey())) {
                say(e.getKey(), pick(FINISHED), 0);
            }
        }
        glows.removeIf(g -> ticks - g.start() > GLOW_TICKS);
        chat();
        advanceSpeech();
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
        place(board);
        drawBoardImage(g, board);
        if (hasPython()) {
            python.setHeight((int) Math.round(BoardScene.HEIGHT * k * Math.abs(g.getTransform().getScaleY())));
            python.paint(g, ox, oy, k);
        }
        drawCastleGlow(g, board);
        drawPieces(g, board);
        g.dispose();
    }

    /** The part of the scene that is shown: with the python there is more room on the left. */
    private static final double LEFT_WITH_PYTHON = 0;
    private static final double LEFT_ALONE = 226;
    private static final double RIGHT = 1290;
    /** The board without the empty floor above and below it. */
    private static final double TOP = 34;
    private static final double BOTTOM = 1046;

    /** The python is only left out when the board would become much smaller next to it. */
    private boolean hasPython() {
        return hasPython(getWidth(), getHeight());
    }

    private static boolean hasPython(double width, double height) {
        return scale(width, height, LEFT_WITH_PYTHON) >= 0.88 * scale(width, height, LEFT_ALONE);
    }

    private static double scale(double width, double height, double left) {
        return Math.min(width / (RIGHT - left), height / (BOTTOM - TOP));
    }

    /** How wide the board is when there is room for {@code width} x {@code height}. */
    static int widthFor(int width, int height) {
        double left = hasPython(width, height) ? LEFT_WITH_PYTHON : LEFT_ALONE;
        return (int) Math.min(width, Math.ceil((RIGHT - left) * scale(width, height, left)));
    }

    private void place(Board board) {
        double left = hasPython() ? LEFT_WITH_PYTHON : LEFT_ALONE;
        k = scale(getWidth(), getHeight(), left);
        ox = hasPython() ? 0 : (getWidth() - (RIGHT - left) * k) / 2 - left * k; // the python touches the window
        oy = getHeight() / 2.0 - (TOP + BOTTOM) / 2 * k;
        if (hasPython()) { // the scene ends at the lower edge of the window or below it, so the python comes from outside
            oy = Math.max(oy, getHeight() - BoardScene.HEIGHT * k);
        }
        cs = BoardScene.BOARD_WIDTH / board.size() * k;
    }

    /** Where the scene is inside this component: x, y and scale. The panel continues the floor around it. */
    double[] scenePlace() {
        if (game != null) {
            place(game.board());
        }
        return new double[] {ox, oy, k};
    }

    /**
     * Draws the floor and the board from a picture that is made once and reused for every frame until the size, the
     * board or the light/dark theme changes. It has the screen's real pixel size, so it stays sharp with Windows
     * display scaling.
     */
    private void drawBoardImage(Graphics2D g, Board board) {
        AffineTransform device = g.getTransform();
        double sx = Math.max(1e-3, Math.abs(device.getScaleX()));
        double sy = Math.max(1e-3, Math.abs(device.getScaleY()));
        List<Object> key = List.of(getWidth(), getHeight(), sx, sy, System.identityHashCode(board), Theme.isDarkMode());
        if (boardImage == null || !key.equals(boardImageKey)) {
            List<Object> sceneKey = List.of(System.identityHashCode(board), Theme.isDarkMode());
            if (scenePicture == null || !sceneKey.equals(scenePictureKey)) {
                scenePicture = BoardScene.picture(board);
                scenePictureKey = sceneKey;
            }
            int w = Math.max(1, (int) Math.ceil(getWidth() * sx));
            int h = Math.max(1, (int) Math.ceil(getHeight() * sy));
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w, h,
                    java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D b = image.createGraphics();
            b.scale(sx, sy);
            paintScene(b, scenePicture, ox, oy, k, getWidth(), getHeight());
            b.dispose();
            boardImage = image;
            boardImageKey = key;
        }
        g.drawImage(boardImage, AffineTransform.getScaleInstance(1 / sx, 1 / sy), null);
    }

    /** Draws a picture of the scene at its place; the floor goes on beyond the edges of the picture. */
    static void paintScene(Graphics2D g, java.awt.image.BufferedImage picture, double x, double y, double k, int width,
                           int height) {
        double sx = Math.abs(g.getTransform().getScaleX());
        int w = (int) Math.round(BoardScene.WIDTH * k * sx);
        int h = (int) Math.round(BoardScene.HEIGHT * k * sx);
        java.awt.image.BufferedImage fitted = w < picture.getWidth() ? ScenePictures.scaled(picture, w, h) : picture;
        int fw = fitted.getWidth();
        int fh = fitted.getHeight();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        int right = (int) Math.ceil(x + BoardScene.WIDTH * k);
        int bottom = (int) Math.ceil(y + BoardScene.HEIGHT * k);
        g.drawImage(fitted, 0, 0, width, height, 2, 2, 3, 3, null);
        g.drawImage(fitted, left, 0, right, top + 1, 0, 1, fw, 2, null);
        g.drawImage(fitted, left, bottom - 1, right, Math.max(bottom, height), 0, fh - 2, fw, fh - 1, null);
        g.drawImage(fitted, 0, top, left + 1, bottom, 1, 0, 2, fh, null);
        g.drawImage(fitted, right - 1, top, Math.max(right, width), bottom, fw - 2, 0, fw - 1, fh, null);
        AffineTransform t = AffineTransform.getTranslateInstance(x, y);
        t.scale(BoardScene.WIDTH * k / fw, BoardScene.HEIGHT * k / fh);
        g.drawImage(fitted, t, null);
    }

    /** A place on the board (in squares) in this component. */
    private Point2D at(double col, double row) {
        Point2D p = BoardScene.at(col, row, game.board().size());
        return new Point2D.Double(ox + p.getX() * k, oy + p.getY() * k);
    }

    private double x(Point2D place) {
        return at(place.getX(), place.getY()).getX();
    }

    private double y(Point2D place) {
        return at(place.getX(), place.getY()).getY();
    }

    private Shape outline(double col, double row, double width, double height) {
        AffineTransform t = AffineTransform.getTranslateInstance(ox, oy);
        t.scale(k, k);
        return t.createTransformedShape(BoardScene.outline(col, row, width, height, game.board().size()));
    }

    /** The pulsing frame around the castle of the player whose turn it is. */
    private void drawCastleGlow(Graphics2D g, Board board) {
        if (game.phase() == Phase.GAME_OVER) {
            return;
        }
        PlayerColor color = game.currentPlayer().color();
        double[] center = board.castleCenter(color);
        double strength = 0.6 + 0.4 * Math.sin((pulse + between()) * Math.PI / 15.0);
        Shape frame = outline(center[1] - 2.98, center[0] - 2.98, 5.96, 5.96);
        java.awt.Rectangle area = frame.getBounds();
        int margin = (int) Math.ceil(cs * 0.3);
        area.grow(margin, margin);
        double scale = Math.max(1, Math.abs(g.getTransform().getScaleX()));
        List<Object> key = List.of(color, area, scale);
        if (castleGlow == null || !key.equals(castleGlowKey)) {
            castleGlow = new java.awt.image.BufferedImage((int) Math.ceil(area.width * scale),
                    (int) Math.ceil(area.height * scale), java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D b = castleGlow.createGraphics();
            b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            b.scale(scale, scale);
            b.translate(-area.x, -area.y);
            for (int i = 3; i >= 1; i--) {
                b.setColor(Theme.withAlpha(Color.WHITE, i == 1 ? 235 : 55));
                b.setStroke(new BasicStroke((float) (cs * (i == 1 ? 0.07 : 0.1 * i)), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                b.draw(frame);
            }
            b.dispose();
            castleGlowKey = key;
        }
        java.awt.Composite before = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) strength));
        AffineTransform t = AffineTransform.getTranslateInstance(area.x, area.y);
        t.scale(1 / scale, 1 / scale);
        g.drawImage(castleGlow, t, null);
        g.setComposite(before);
    }

    /** The text on a token's badge: its colour letter and number, for example "R2" (NFR-08). */
    static String badgeText(com.eduludo.Model.Piece piece) {
        return piece.owner().color().displayName().substring(0, 1) + piece.number();
    }

    /** A dark pill with the letter and number, framed in the colour of the team; every badge is drawn only once. */
    private void tokenBadge(Graphics2D g, com.eduludo.Model.Piece piece, double cx, double cy, double radius, Color frame) {
        double scale = Math.max(1, Math.abs(g.getTransform().getScaleX()));
        int pixels = Math.max(4, (int) Math.round(radius * scale));
        java.awt.image.BufferedImage image = badges.computeIfAbsent(badgeText(piece) + pixels, key -> {
            java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(pixels * 4, pixels * 3,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D d = b.createGraphics();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            drawBadge(d, piece, pixels * 2, pixels * 1.5, pixels, frame);
            d.dispose();
            return b;
        });
        AffineTransform t = AffineTransform.getTranslateInstance(cx, cy);
        t.scale(radius / pixels, radius / pixels);
        t.translate(-pixels * 2, -pixels * 1.5);
        g.drawImage(image, t, null);
    }

    private void drawBadge(Graphics2D g, com.eduludo.Model.Piece piece, double cx, double cy, double radius, Color frame) {
        String label = badgeText(piece);
        RoundRectangle2D badge = new RoundRectangle2D.Double(cx - radius * 1.5, cy - radius, radius * 3, radius * 2,
                radius * 1.8, radius * 1.8);
        g.setColor(new Color(0x0F1A38));
        g.fill(badge);
        g.setColor(frame);
        g.setStroke(new BasicStroke((float) Math.max(1.2, radius / 4.5)));
        g.draw(badge);
        g.setColor(Color.WHITE);
        Font font = Theme.BOARD_SYMBOL.deriveFont((float) (cs * 0.9));
        Shape outline = font.createGlyphVector(g.getFontRenderContext(), label).getOutline();
        java.awt.geom.Rectangle2D b = outline.getBounds2D();
        double scale = Math.min(radius * 1.15 / Math.max(1, b.getHeight()), radius * 2.1 / Math.max(1, b.getWidth()));
        AffineTransform t = new AffineTransform();
        t.translate(cx, cy);
        t.scale(scale, scale);
        t.translate(-b.getCenterX(), -b.getCenterY());
        g.fill(t.createTransformedShape(outline));
    }


    /** How long a passed square stays lit, in ticks. */
    private static final int GLOW_TICKS = 14;

    private void drawGlows(Graphics2D g) {
        for (Glow glow : glows) {
            double age = (ticks - glow.start() + between()) / GLOW_TICKS;
            double strength = Math.max(0, Math.min(1, Math.min(age * 8 + 0.2, 1 - age)));
            g.setColor(Theme.withAlpha(BoardScene.teamColour(glow.colour()), (int) (95 * strength)));
            g.fill(outline(glow.cell().col() + 0.06, glow.cell().row() + 0.06, 0.88, 0.88));
        }
    }

    private void drawPieces(Graphics2D g, Board board) {
        hits.clear();
        Set<Piece> movable = movablePieces();
        Map<Cell, List<Piece>> byCell = new LinkedHashMap<>();
        Map<Piece, Point2D> positions = new HashMap<>();
        Map<Piece, Double> sizes = new HashMap<>();
        for (Player player : game.players()) {
            List<Cell> path = board.path(player.color());
            for (Piece piece : player.pieces()) {
                Motion motion = motions.get(piece);
                if (motion != null) {
                    positions.put(piece, motion.location(between()));
                    // It grows a little at the top of its flight, as if it came closer to the camera.
                    double t = Math.max(0, motion.frame() + between() - KO_IMPACT) / (KO_LENGTH - KO_IMPACT);
                    sizes.put(piece, 1 + 0.45 * Math.sin(Math.min(1, t) * Math.PI));
                } else if (!glides.containsKey(piece)) {
                    int index = shown.getOrDefault(piece, piece.position());
                    if (index == Piece.IN_CASTLE) {
                        positions.put(piece, castlePlace(piece));
                    } else {
                        byCell.computeIfAbsent(path.get(index), c -> new ArrayList<>()).add(piece);
                    }
                }
            }
        }
        for (Map.Entry<Cell, List<Piece>> e : byCell.entrySet()) {
            List<Piece> list = e.getValue();
            for (int i = 0; i < list.size(); i++) {
                double dx = 0;
                double dy = 0;
                if (list.size() == 2) {
                    dx = i == 0 ? -0.24 : 0.24;
                } else if (list.size() > 2) {
                    dx = (i % 2 == 0) ? -0.25 : 0.25;
                    dy = (i / 2 == 0) ? -0.25 : 0.25;
                }
                positions.put(list.get(i), new Point2D.Double(e.getKey().col() + 0.5 + dx, e.getKey().row() + 0.5 + dy));
                sizes.put(list.get(i), list.size() == 1 ? 1.0 : list.size() == 2 ? 0.74 : 0.62);
            }
        }
        // far pieces first, the ones that can be picked and the flying ones on top
        List<Piece> order = new ArrayList<>(positions.keySet());
        order.sort(Comparator.comparingDouble(p -> positions.get(p).getY()));
        order.sort((a, b) -> Boolean.compare(movable.contains(a), movable.contains(b)));
        order.sort((a, b) -> Boolean.compare(motions.containsKey(a), motions.containsKey(b)));
        Map<Piece, Point2D> heads = new IdentityHashMap<>();
        drawGlows(g);
        drawImpactBursts(g);
        boolean flyingDrawn = false;
        for (Piece piece : order) {
            if (motions.containsKey(piece) && !flyingDrawn) {
                flyingDrawn = true;
                glides.forEach((p, glide) -> drawMoving(g, p, glide, heads));
            }
            drawWaiting(g, piece, positions.get(piece), sizes.getOrDefault(piece, 1.0), movable, heads);
        }
        if (!flyingDrawn) {
            glides.forEach((p, glide) -> drawMoving(g, p, glide, heads));
        }
        drawDizzyStars(g, heads);
        drawSpeech(g, heads);
    }

    private void drawWaiting(Graphics2D g, Piece piece, Point2D place, double size, Set<Piece> movable,
                             Map<Piece, Point2D> heads) {
        double t = (ticks + between()) * TICK_MS / 1000.0;
        double phase = (piece.owner().color().ordinal() * 4 + piece.number()) * 1.7;
        double px = x(place);
        double py = y(place);
        double r = 0.46 * cs * size;
        boolean canMove = movable.contains(piece);
        Color base = BoardScene.teamColour(piece.owner().color());
        java.awt.Composite before = g.getComposite();
        if (canMove) {
            double glow = 0.5 + 0.5 * Math.sin((pulse + between()) / 30.0 * 2 * Math.PI);
            double gr = r * (1.28 + 0.08 * glow);
            Ellipse2D ring = new Ellipse2D.Double(px - gr, py - gr, gr * 2, gr * 2);
            g.setColor(new Color(255, 217, 90, 70 + (int) (60 * glow)));
            g.fill(ring);
            g.setColor(new Color(255, 217, 90, 170 + (int) (85 * glow)));
            g.setStroke(new BasicStroke((float) Math.max(2, cs / 14)));
            g.draw(ring);
        } else if (game.phase() == Phase.CHOOSING_MOVE && interactive.getAsBoolean()) {
            g.setComposite(AlphaComposite.SrcOver.derive(0.62f));
        }
        double turn = 0;
        double lift = 0;
        double scale = 1 + 0.025 * Math.sin(t * 2.4 + phase);
        boolean tongue = (t + phase) % 4.6 < 0.32;
        Motion knockout = motions.get(piece);
        long dizzy = dizzyUntil.getOrDefault(piece, 0L) - ticks;
        long punch = punchUntil.getOrDefault(piece, 0L) - ticks;
        if (knockout != null) {
            double f = knockout.frame() + between();
            turn = f < KO_IMPACT ? Math.sin(f * 2.6) * 0.25 : (f - KO_IMPACT) * 0.55;
            tongue = true;
        } else if (piece.isInCastle() && shown.getOrDefault(piece, Piece.IN_CASTLE) != Piece.IN_CASTLE) {
            turn = Math.sin(t * 40) * 0.07; // captured, but the attacker is still on its way: shaking with fear
        } else if (dizzy > 0) {
            turn = Math.sin(t * 6) * 0.22 * Math.min(1, dizzy / 12.0);
        } else if (punch > 0) {
            scale *= 1 + 0.16 * Math.sin((1 - punch / (double) PUNCH_TICKS) * Math.PI);
            tongue = true;
        } else if (canMove) {
            double hop = Math.abs(Math.sin(t * 6 + phase)); // "Pick me!"
            lift = hop * 0.16 * cs;
            tongue = hop > 0.6;
        } else if (piece.isFinished()) {
            lift = Math.abs(Math.sin(t * 4 + phase)) * 0.1 * cs;
        }
        if (speaking(piece) != null) {
            tongue = (ticks / 3) % 2 == 0;
            scale *= 1 + 0.03 * Math.sin(t * 14);
        }
        SnakePainter.waiting(g, piece.owner().color(), tongue, px, py - lift - 0.05 * cs * size,
                SnakePainter.PICTURE * cs * size * scale, turn);
        double hy = py - lift - 0.54 * cs * size;
        tokenBadge(g, piece, px, hy, 0.17 * cs * Math.max(0.8, size), base);
        g.setComposite(before);
        hits.add(new Hit(new Ellipse2D.Double(px - r * 1.2, py - r * 1.35, r * 2.4, r * 2.6), piece));
        heads.put(piece, new Point2D.Double(px, hy - 0.17 * cs));
    }

    /** A snake on its way: it uncoils where it was, glides over the squares and coils up where it arrives. */
    private void drawMoving(Graphics2D g, Piece piece, Glide glide, Map<Piece, Point2D> heads) {
        PlayerColor colour = piece.owner().color();
        double size = BoardScene.BOARD_WIDTH / game.board().size() / 56.8;
        double head = glide.way.head(glide.seconds);
        double tail = glide.way.tail(glide.seconds);
        double width = SnakePainter.PICTURE * cs;
        double leaving = 1 - soft(head / 48);
        double arriving = soft((tail - (glide.way.end() - 90)) / 80);
        Graphics2D b = (Graphics2D) g.create();
        b.translate(ox, oy);
        b.scale(k, k);
        double unit = 1 / k;
        if (leaving > 0) {
            coil(b, colour, glide.way.at(0), width * unit * (0.75 + 0.25 * leaving), leaving);
        }
        double[] at = glide.way.at(head);
        if (arriving < 1 && head - tail >= 2) {
            SnakePainter.body(b, colour, glide.way, tail, head, size);
            double angle = glide.way.angle(head);
            if (Double.isNaN(glide.look)) {
                glide.look = angle;
            }
            // the head follows the way softly, it never jumps
            glide.look += Math.IEEEremainder(angle - glide.look, 2 * Math.PI) * 0.16;
            boolean tongue = (ticks % 18) < 5;
            SnakePainter.head(b, colour, tongue, glide.look, at[0], at[1], width * unit);
        }
        if (arriving > 0) {
            coil(b, colour, glide.way.at(glide.way.end()), width * unit * (0.7 + 0.3 * arriving), arriving);
        }
        b.dispose();
        double px = ox + at[0] * k;
        double py = oy + at[1] * k - 0.54 * cs;
        tokenBadge(g, piece, px, py, 0.17 * cs, BoardScene.teamColour(colour));
        heads.put(piece, new Point2D.Double(px, py - 0.17 * cs));
    }

    private static void coil(Graphics2D g, PlayerColor colour, double[] at, double width, double strength) {
        java.awt.Composite before = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, strength))));
        SnakePainter.waiting(g, colour, false, at[0], at[1] - 0.05 * width / SnakePainter.PICTURE, width, 0);
        g.setComposite(before);
    }

    private static double soft(double u) {
        double v = Math.max(0, Math.min(1, u));
        return v * v * (3 - 2 * v);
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
            double cx = x(m.from());
            double cy = y(m.from()) - cs * 0.3;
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
                b.fill(BoardScene.star(sx, sy, cs * 0.12, cs * 0.05));
                b.setColor(new Color(0xB8860B));
                b.setStroke(new BasicStroke(1f));
                b.draw(BoardScene.star(sx, sy, cs * 0.12, cs * 0.05));
            }
            b.dispose();
        }
    }

    // ------------------------------------------------------------------ speech bubbles

    /**
     * One line a snake says, shown in a bubble between two animation ticks; {@code piece} is null for the big python.
     * Otherwise only the team whose turn it is talks, except for {@code always} lines (reactions to what happened).
     */
    private record Speech(Piece piece, String text, long start, long end, boolean always) {
    }

    /** How long a line stays on screen, in animation ticks (50 ms each). */
    private static final int SPEECH_TICKS = 60;
    private static final int SHORT_TICKS = 34;
    private static final int SPEECH_GAP_TICKS = 5;
    private static final int LATE_TICKS = 110;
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
        pendingSpeeches.removeIf(s -> !s.always() && s.piece() == piece && s.start() < end && start < s.end());
        pendingSpeeches.add(new Speech(piece, text, start, end, false));
    }

    private String teamLine(Piece piece, SnakeLines.When when) {
        return SnakeLines.pick(piece.owner().color(), when, chatter);
    }

    /** A reaction that any team may say, also when it is not its turn. */
    private void react(Piece piece, SnakeLines.When when, int delay) {
        pendingSpeeches.add(new Speech(piece, teamLine(piece, when), ticks + delay, ticks + delay + SHORT_TICKS, true));
    }

    private void pythonSays(String[] lines, int delay) {
        pendingSpeeches.add(new Speech(null, pick(lines), ticks + delay, ticks + delay + SPEECH_TICKS, true));
    }

    /** The python comments on what happens in the game. */
    void comment(com.eduludo.Model.GameEvent.Type type, boolean six) {
        if (game == null) {
            return;
        }
        switch (type) {
            case ROLLED -> {
                if (six && chatter.nextInt(100) < 45) {
                    pythonSays(SnakeLines.PYTHON_SIX, 6);
                }
            }
            case NO_MOVES -> {
                if (chatter.nextInt(100) < 30) {
                    pythonSays(SnakeLines.PYTHON_NO_MOVE, 4);
                }
            }
            case MOVED -> {
                if (chatter.nextInt(100) < 22) {
                    pythonSays(SnakeLines.PYTHON_NICE_MOVE, 25);
                }
            }
            case QUESTION_ASKED -> pythonSays(SnakeLines.PYTHON_QUESTION, 0);
            case GAME_OVER -> pythonSays(SnakeLines.PYTHON_WINNER, 10);
            case SURPRISE -> {
                List<Piece> team = game.currentPlayer().pieces();
                team.stream().filter(p -> !p.isInCastle() && !p.isFinished()).findFirst()
                        .ifPresent(p -> react(p, SnakeLines.When.SURPRISE, 6));
            }
            default -> { }
        }
    }

    /** After a question: the python says whether it was right, then the snake that moves has the last word. */
    void answered(Piece piece, boolean right) {
        pythonSays(right ? SnakeLines.PYTHON_RIGHT : SnakeLines.PYTHON_WRONG, 0);
        if (piece != null) {
            react(piece, right ? SnakeLines.When.RIGHT : SnakeLines.When.WRONG, 10);
        }
    }

    private boolean isActiveSpeaker(Piece piece) {
        return game.phase() != Phase.GAME_OVER && piece.owner() == game.currentPlayer();
    }

    private boolean canSpeak(Speech speech) {
        return speech.always() || speech.piece() == null || isActiveSpeaker(speech.piece());
    }

    private void advanceSpeech() {
        // a comment that had to wait too long does not fit any more
        pendingSpeeches.removeIf(speech -> !canSpeak(speech) || ticks - speech.start() > LATE_TICKS);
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
                .min(Comparator.comparing((Speech speech) -> !speech.always()).thenComparingLong(Speech::start))
                .orElse(null);
        if (next == null) {
            return;
        }
        pendingSpeeches.remove(next);
        currentSpeech = new Speech(next.piece(), next.text(), ticks, ticks + next.end() - next.start(),
                next.always());
        if (isShowing()) {
            currentPlayback = speechAudio.play(currentSpeech.text(),
                    currentSpeech.piece() == null ? null : currentSpeech.piece().owner().color());
        }
    }

    private boolean isSpeechPlaying() {
        return currentPlayback != null && !currentPlayback.isDone();
    }

    /** The line a piece is saying right now, or null. */
    private Speech speaking(Piece piece) {
        return currentSpeech != null && piece != null && currentSpeech.piece() == piece ? currentSpeech : null;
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
     * Schedules capture reactions: a word from both snakes in their own style, or a longer argument of which only the
     * team whose turn it is can say its lines.
     */
    private void reactToCapture(Piece victim, Piece attacker) {
        if (attacker == null) {
            say(victim, pick(CAPTURED), 0);
        } else if (chatter.nextInt(100) < 65) {
            react(attacker, SnakeLines.When.CAPTURE, 3);
            if (chatter.nextInt(3) == 0) {
                pythonSays(SnakeLines.PYTHON_CAPTURED, 4);
            } else {
                react(victim, SnakeLines.When.CAPTURED, 4);
            }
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

    /**
     * Every five to six seconds somebody talks: two pieces have a little chat, one piece mumbles to itself, the python
     * says something or asks a snake, or it goes to its other place.
     */
    private void chat() {
        Set<Piece> movable = movablePieces();
        boolean startedChoosing = !movable.isEmpty() && !choosing;
        choosing = !movable.isEmpty();
        if (ticks < nextChat || ticks < nextSpeech || currentSpeech != null || !pendingSpeeches.isEmpty()
                || game.phase() == Phase.GAME_OVER) {
            return;
        }
        nextChat = ticks + 95 + chatter.nextInt(25);
        if (startedChoosing && chatter.nextInt(3) == 0) {
            List<Piece> list = new ArrayList<>(movable);
            say(list.get(chatter.nextInt(list.size())), pick(PICK_ME), 0);
            return;
        }
        List<Piece> team = game.currentPlayer().pieces();
        switch (chats++ % 4) {
            case 1 -> {
                pythonSays(SnakeLines.PYTHON_GREETING, 0);
                return;
            }
            case 2 -> {
                if (chats % 8 < 4) { // a question of the python and the answer of a snake
                    Piece asked = team.get(chatter.nextInt(team.size()));
                    pythonSays(new String[] {SnakeLines.pythonAsks(asked.owner().color())}, 0);
                    react(asked, SnakeLines.When.REPLY, 1);
                } else {
                    Piece bored = team.get(chatter.nextInt(team.size()));
                    say(bored, teamLine(bored, SnakeLines.When.WAITING), 0);
                }
                return;
            }
            case 3 -> {
                if (hasPython() && !python.isMoving()) {
                    pythonSays(python.isBelow() ? SnakeLines.PYTHON_BACK : SnakeLines.PYTHON_LEAVING, 0);
                    python.changePlace();
                    return;
                }
            }
            default -> { }
        }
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
        boolean big = s.piece() == null;
        if (!big && heads.get(s.piece()) == null) {
            return;
        }
        float size = (float) Math.max(12, Math.min(big ? 26 : 21, big ? 25 * k : cs * 0.37));
        Font font = Theme.BODY_BOLD.deriveFont(size);
        java.awt.FontMetrics fm = g.getFontMetrics(font);
        long left = s.end() - ticks;
        float alpha = isSpeechPlaying() ? 1f : (float) Math.max(0, Math.min(1, left / 5.0));
        double pad = size * 0.72;
        double w = fm.stringWidth(s.text()) + pad * 2;
        double h = fm.getAscent() + fm.getDescent() + pad;
        double tail = size * 0.6;
        double tipX;
        double tipY;
        double bx;
        double by;
        Path2D pointer = new Path2D.Double();
        if (big) {
            // beside the head of the python; without the python in the corner of the board
            tipX = hasPython() ? ox + 212 * k : 12;
            tipY = hasPython() ? oy + (python.isBelow() ? 680 : 200) * k : 12 + h / 2;
            bx = tipX + tail;
            by = tipY - h * 0.62;
            pointer.moveTo(bx + 1, tipY - tail * 0.5);
            pointer.lineTo(tipX, tipY + tail * 0.35);
            pointer.lineTo(bx + 1, tipY + tail * 0.4);
        } else {
            Point2D head = heads.get(s.piece());
            tipX = head.getX();
            boolean below = head.getY() - tail - h < 4;
            tipY = below ? head.getY() + cs * 1.05 : head.getY() - cs * 0.04;
            bx = Math.max(4, Math.min(getWidth() - w - 4, tipX - w / 2));
            by = below ? tipY + tail : tipY - tail - h;
            double px = Math.max(bx + h * 0.4, Math.min(bx + w - h * 0.4, tipX));
            double edge = below ? by + 1 : by + h - 1;
            pointer.moveTo(px - tail * 0.55, edge);
            pointer.lineTo(tipX, tipY);
            pointer.lineTo(px + tail * 0.55, edge);
        }
        pointer.closePath();
        // Pop in with a small overshoot.
        double age = Math.min(1, (ticks - s.start() + between()) / 4.0);
        double pop = Math.max(0.05, 1 + 2.7 * Math.pow(age - 1, 3) + 1.7 * Math.pow(age - 1, 2));
        Graphics2D b = (Graphics2D) g.create();
        b.setComposite(AlphaComposite.SrcOver.derive(alpha));
        b.translate(tipX, tipY);
        b.scale(pop, pop);
        b.translate(-tipX, -tipY);
        java.awt.geom.Area shape = new java.awt.geom.Area(new RoundRectangle2D.Double(bx, by, w, h, h * 0.75, h * 0.75));
        shape.add(new java.awt.geom.Area(pointer));
        for (int i = 0; i < 3; i++) {
            b.setColor(new Color(5, 10, 30, 26));
            b.setStroke(new BasicStroke(1 + 3f * i, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Shape shadow = AffineTransform.getTranslateInstance(0, 3).createTransformedShape(shape);
            b.fill(shadow);
            b.draw(shadow);
        }
        b.setColor(Color.WHITE);
        b.fill(shape);
        b.setColor(big ? new Color(0x3CB371) : BoardScene.teamColour(s.piece().owner().color()));
        b.setStroke(new BasicStroke(Math.max(1.6f, size * 0.13f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        b.draw(shape);
        b.setFont(font);
        b.setColor(new Color(0x14224A));
        b.drawString(s.text(), (float) (bx + pad), (float) (by + pad / 2 + fm.getAscent()));
        b.dispose();
    }
}
