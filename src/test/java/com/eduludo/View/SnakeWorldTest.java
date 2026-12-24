package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Question;
import com.eduludo.Model.Square;
import com.eduludo.Model.SquareType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The 3D board, the snakes that glide over it, and the big python beside it. */
class SnakeWorldTest {

    private static Game game(Difficulty difficulty, long seed) {
        return Game.builder().difficulty(difficulty).random(new Random(seed))
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0))
                .addPlayer("Dana", PlayerColor.RED, false).addPlayer("Omar", PlayerColor.BLUE, false).build();
    }

    @Test
    @DisplayName("FR-4.6 a snake moves 4 to 8 squares per second over every distance, start and stop included")
    void snakesKeepTheSpeedOfTheRequirement() {
        for (int squares = 1; squares <= 36; squares++) {
            List<double[]> points = new ArrayList<>();
            for (int i = 0; i <= squares; i++) {
                points.add(new double[] {Math.min(i, 6) * 56.8, Math.max(0, i - 6) * 56.8}); // round a corner
            }
            SnakeWay way = new SnakeWay(points, SnakeWay.unitsPerSecond());
            double speed = squares / way.seconds();
            assertTrue(speed >= 4 && speed <= 8, squares + " squares: " + speed + " per second");
            assertEquals(way.end(), way.head(way.seconds()), 1e-6);
            assertEquals(squares, way.reached(way.end()));
        }
    }

    @Test
    void aSnakeGlidesForwardWithoutAJump() {
        List<double[]> points = List.of(new double[] {0, 0}, new double[] {56.8, 0}, new double[] {113.6, 0},
                new double[] {113.6, 56.8}, new double[] {113.6, 113.6});
        SnakeWay way = new SnakeWay(points, SnakeWay.unitsPerSecond());
        double before = 0;
        for (double t = 0; t <= way.allSeconds(); t += 1 / 60.0) {
            double head = way.head(t);
            assertTrue(head >= before - 1e-9 && head - before < 7, "step of " + (head - before));
            assertTrue(way.tail(t) <= head);
            double[] a = way.at(before);
            double[] b = way.at(head);
            assertTrue(Math.hypot(a[0] - b[0], a[1] - b[1]) < 9, "no jump on the screen");
            before = head;
        }
        assertEquals(way.end(), way.tail(way.allSeconds()), 1e-6);
        double[] arrived = way.at(way.end());
        assertEquals(113.6, arrived[0], 0.5);
        assertEquals(113.6, arrived[1], 0.5);
    }

    /** Every special square of a game is where the model says, in its own colour and with its sign. */
    @Test
    void theBoardPictureShowsTheSquaresOfTheGame() {
        for (Difficulty difficulty : Difficulty.values()) {
            Game game = game(difficulty, 7);
            BufferedImage empty = BoardScene.empty(game.board());
            BufferedImage picture = BoardScene.picture(game.board());
            double scale = picture.getWidth() / BoardScene.WIDTH;
            int changed = 0;
            for (Square square : game.board().squares()) {
                Point2D p = BoardScene.at(square.cell().col() + 0.14, square.cell().row() + 0.5, game.board().size());
                int x = (int) (p.getX() * scale);
                int y = (int) (p.getY() * scale);
                boolean coloured = square.type() == SquareType.QUESTION || square.type() == SquareType.SURPRISE
                        || square.type() == SquareType.START;
                if (coloured) {
                    changed++;
                    assertTrue(difference(empty.getRGB(x, y), picture.getRGB(x, y)) > 40, difficulty + " " + square);
                } else if (square.type() == SquareType.REGULAR) {
                    assertEquals(empty.getRGB(x, y), picture.getRGB(x, y), difficulty + " " + square);
                }
            }
            assertTrue(changed >= 4, "start squares at least");
        }
    }

    private static int difference(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
                + Math.abs((a & 255) - (b & 255));
    }

    @Test
    void theFilmBesideTheBoardCanStartAtEveryPose() {
        for (boolean dark : new boolean[] {true, false}) {
            PythonFilm film = PythonFilm.beside(dark);
            assertEquals(30, film.framesPerSecond());
            for (int frame : new int[] {0, 120, 276, 396, 467, 0}) {
                BufferedImage image = film.frame(frame);
                assertTrue(image.getWidth() >= BoardPython.WIDTH && image.getHeight() == 1080);
            }
        }
    }

    @Test
    void everySnakeAndEveryDieHasItsPicture() {
        for (PlayerColor colour : PlayerColor.values()) {
            assertEquals(40, SnakePainter.image(colour, 40).getWidth());
        }
        for (String kind : new String[] {"normal", "boost", "ultra"}) {
            for (int value = 1; value <= 6; value++) {
                assertNotNull(ScenePictures.get("die-" + kind + "-" + value + ".png"));
            }
        }
    }
}
