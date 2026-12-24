package com.eduludo.View;

import com.eduludo.Model.Board;
import com.eduludo.Model.Cell;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.Square;
import com.eduludo.Model.SquareType;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;

/**
 * The board as a 3D picture. The picture shows an empty board, because the special squares are somewhere else in every
 * game: their colours and signs are laid over it here, so the light and the shadows of the picture stay.
 * Places are measured in a scene of 1920 x 1080 units.
 */
final class BoardScene {

    static final double WIDTH = 1920;
    static final double HEIGHT = 1080;
    /** Average width of the whole board in the scene. */
    static final double BOARD_WIDTH = 966;

    /** Corners of the board surface in the scene (the camera looks at it slightly from the front). */
    private static final double TOP_LEFT = 289.90;
    private static final double TOP_RIGHT = 1223.97;
    private static final double TOP_Y = 60.50;
    private static final double BOTTOM_LEFT = 257.43;
    private static final double BOTTOM_RIGHT = 1256.44;
    private static final double BOTTOM_Y = 1004.36;
    /** How much smaller things are at the far side than at the near side. */
    private static final double DEPTH = (TOP_RIGHT - TOP_LEFT) / (BOTTOM_RIGHT - BOTTOM_LEFT);

    /** Pixels of one square in the drawing of the signs. */
    private static final int SIGN = 96;
    private static final int PAPER = 0xF3F5FC;
    private static final Color SAFE = new Color(0xFFF0C2);
    private static final Color STAR = new Color(0xF0A81C);
    private static final Color SURPRISE = new Color(0x8A5CF0);
    private static final Color RIBBON = new Color(0xFFC94D);

    private BoardScene() {
    }

    /** Where a place on the board is in the scene; col and row are counted in squares and may be fractions. */
    static Point2D.Double at(double col, double row, int size) {
        double u = col / size;
        double v = row / size;
        double w = 1 / DEPTH + (1 - 1 / DEPTH) * v; // seen from the front: far rows are closer together
        double t = v / w;
        double left = TOP_LEFT + (BOTTOM_LEFT - TOP_LEFT) * t;
        double right = TOP_RIGHT + (BOTTOM_RIGHT - TOP_RIGHT) * t;
        return new Point2D.Double(left + (right - left) * u, TOP_Y + (BOTTOM_Y - TOP_Y) * t);
    }

    /** The outline of a rectangle on the board, in scene units. */
    static Path2D outline(double col, double row, double width, double height, int size) {
        Path2D p = new Path2D.Double();
        double[][] corners = {{col, row}, {col + width, row}, {col + width, row + height}, {col, row + height}};
        for (int i = 0; i < 4; i++) {
            Point2D c = at(corners[i][0], corners[i][1], size);
            if (i == 0) {
                p.moveTo(c.getX(), c.getY());
            } else {
                p.lineTo(c.getX(), c.getY());
            }
        }
        p.closePath();
        return p;
    }

    /** The picture of an empty board of this level. */
    static BufferedImage empty(Board board) {
        return ScenePictures.of("board-" + board.difficulty().name().toLowerCase(Locale.ROOT));
    }

    /** The picture of the board with the squares of this game. */
    static BufferedImage picture(Board board) {
        BufferedImage source = empty(board);
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.dispose();
        int[] pixels = ((java.awt.image.DataBufferInt) result.getRaster().getDataBuffer()).getData();
        double scale = w / WIDTH;
        int n = board.size();
        for (Square square : board.squares()) {
            if (square.type() == SquareType.REGULAR || isFinish(board, square.cell())) {
                continue;
            }
            int[] sign = sign(board, square);
            Rectangle2D area = outline(square.cell().col(), square.cell().row(), 1, 1, n).getBounds2D();
            for (int y = (int) (area.getMinY() * scale); y <= Math.min(h - 1, area.getMaxY() * scale); y++) {
                double t = ((y + 0.5) / scale - TOP_Y) / (BOTTOM_Y - TOP_Y);
                double row = t / DEPTH / (1 - (1 - 1 / DEPTH) * t) * n - square.cell().row();
                double left = TOP_LEFT + (BOTTOM_LEFT - TOP_LEFT) * t;
                double right = TOP_RIGHT + (BOTTOM_RIGHT - TOP_RIGHT) * t;
                for (int x = (int) (area.getMinX() * scale); x <= Math.min(w - 1, area.getMaxX() * scale); x++) {
                    double col = ((x + 0.5) / scale - left) / (right - left) * n - square.cell().col();
                    if (col >= 0 && col < 1 && row >= 0 && row < 1) {
                        pixels[y * w + x] = lit(pixels[y * w + x], sample(sign, col * SIGN, row * SIGN));
                    }
                }
            }
        }
        return result;
    }

    private static boolean isFinish(Board board, Cell cell) {
        for (PlayerColor c : PlayerColor.values()) {
            List<Cell> path = board.path(c);
            if (path.get(path.size() - 1).equals(cell)) {
                return true;
            }
        }
        return false;
    }

    /** The colour of the sign in the light that falls on the white square. */
    private static int lit(int light, int colour) {
        int r = Math.min(255, (light >> 16 & 255) * (colour >> 16 & 255) / (PAPER >> 16 & 255));
        int g = Math.min(255, (light >> 8 & 255) * (colour >> 8 & 255) / (PAPER >> 8 & 255));
        int b = Math.min(255, (light & 255) * (colour & 255) / (PAPER & 255));
        return r << 16 | g << 8 | b;
    }

    private static int sample(int[] image, double x, double y) {
        int ix = Math.max(0, Math.min(SIGN - 2, (int) (x - 0.5)));
        int iy = Math.max(0, Math.min(SIGN - 2, (int) (y - 0.5)));
        double fx = Math.max(0, Math.min(1, x - 0.5 - ix));
        double fy = Math.max(0, Math.min(1, y - 0.5 - iy));
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            double top = (image[iy * SIGN + ix] >> shift & 255) * (1 - fx) + (image[iy * SIGN + ix + 1] >> shift & 255) * fx;
            double low = (image[iy * SIGN + SIGN + ix] >> shift & 255) * (1 - fx)
                    + (image[iy * SIGN + SIGN + ix + 1] >> shift & 255) * fx;
            result |= (int) Math.round(top * (1 - fy) + low * fy) << shift;
        }
        return result;
    }

    // ------------------------------------------------------------------ the signs on the squares

    static Color teamColour(PlayerColor c) {
        return new Color(switch (c) {
            case RED -> 0xF2606F;
            case GREEN -> 0x3FC48E;
            case YELLOW -> 0xF9C944;
            case BLUE -> 0x5A8DF7;
        });
    }

    private static Color questionColour(QuestionLevel level) {
        return new Color(switch (level) {
            case EASY -> 0x43C98B;
            case MEDIUM -> 0xFFC93C; // yellow, as the assignment asks
            case HARD -> 0xF0525F;
        });
    }

    private static int[] sign(Board board, Square square) {
        BufferedImage image = new BufferedImage(SIGN, SIGN, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(switch (square.type()) {
            case SAFE -> SAFE;
            case START, HOME -> teamColour(square.owner());
            case QUESTION -> questionColour(square.questionLevel());
            case SURPRISE -> SURPRISE;
            default -> new Color(PAPER);
        });
        g.fillRect(0, 0, SIGN, SIGN);
        switch (square.type()) {
            case SAFE -> {
                g.setColor(STAR);
                g.fill(star(SIGN / 2.0, SIGN * 0.53, SIGN * 0.36, SIGN * 0.165));
            }
            case START -> {
                text(g, "#", 0.5, 0.48, 0.56, Color.WHITE);
                text(g, square.owner().displayName().substring(0, 1), 0.84, 0.8, 0.22, Color.WHITE);
            }
            case QUESTION -> {
                Color ink = square.questionLevel() == QuestionLevel.MEDIUM ? new Color(0x3A2A00) : Color.WHITE;
                text(g, "?", 0.47, 0.5, 0.66, ink);
                text(g, square.questionLevel().displayName().substring(0, 1), 0.82, 0.79, 0.24, ink);
            }
            case SURPRISE -> gift(g);
            case ARROW -> arrow(g, board, square);
            default -> { }
        }
        g.dispose();
        return image.getRGB(0, 0, SIGN, SIGN, null, 0, SIGN);
    }

    /** A sign as an outline, so no font can turn it into an emoji; centre and height are parts of the square. */
    private static void text(Graphics2D g, String text, double x, double y, double height, Color colour) {
        Font font = new Font(Theme.HEADING.getFamily(), Font.BOLD, 90);
        Shape shape = font.createGlyphVector(g.getFontRenderContext(), text).getOutline();
        Rectangle2D b = shape.getBounds2D();
        AffineTransform t = AffineTransform.getTranslateInstance(x * SIGN, y * SIGN);
        double scale = height * SIGN / b.getHeight();
        t.scale(scale, scale);
        t.translate(-b.getCenterX(), -b.getCenterY());
        g.setColor(colour);
        g.fill(t.createTransformedShape(shape));
    }

    private static void gift(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fillRoundRect(21, 41, 54, 37, 8, 8);
        g.fillRoundRect(16, 28, 64, 17, 7, 7);
        g.setColor(RIBBON);
        g.fillRect(42, 28, 12, 50);
        g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(25, 12, 22, 18, -10, 260);
        g.drawArc(48, 12, 22, 18, -70, 260);
    }

    /** The arrow points along the way of its colour. */
    private static void arrow(Graphics2D g, Board board, Square square) {
        List<Cell> path = board.path(square.owner());
        int index = path.indexOf(square.cell());
        if (index < 0 || index + 1 >= path.size()) {
            return;
        }
        Cell next = path.get(index + 1);
        g.translate(SIGN / 2.0, SIGN / 2.0);
        g.rotate(Math.atan2(next.row() - square.cell().row(), next.col() - square.cell().col()));
        Path2D a = new Path2D.Double();
        double[][] points = {{-32, -8}, {3, -8}, {3, -26}, {33, 0}, {3, 26}, {3, 8}, {-32, 8}};
        a.moveTo(points[0][0], points[0][1]);
        for (double[] p : points) {
            a.lineTo(p[0], p[1]);
        }
        a.closePath();
        g.setColor(square.owner() == PlayerColor.YELLOW ? new Color(0xE09A00) : teamColour(square.owner()));
        g.fill(a);
    }

    static Path2D star(double cx, double cy, double outer, double inner) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            if (i == 0) {
                p.moveTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
            } else {
                p.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
            }
        }
        p.closePath();
        return p;
    }
}
