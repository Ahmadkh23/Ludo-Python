package com.eduludo.Model;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Properties that must hold for every board of every level, rather than for one hand-picked example.
 * These catch geometry mistakes that a single fixed assertion would miss: a path that jumps over a gap,
 * a colour whose arrow ends up on someone else's square, or a random square that replaces a fixed one.
 */
public class BoardInvariantTest {

    /** Track length per level: the 52-square loop plus one perimeter per extra ring. */
    private static int expectedTrackCells(Difficulty d) {
        int cells = 52;
        for (int k = 0; k < d.outerRings(); k++) {
            int side = d.gridSize() - 2 * k;
            cells += 4 * side - 4;
        }
        return cells;
    }

    @Test
    void everyPathIsContinuousUniqueAndEndsOnItsOwnHomeSquares() {
        for (Difficulty d : Difficulty.values()) {
            Board board = BoardFactory.createLayout(d);
            int finish = board.finishIndex();
            Set<Cell> starts = new LinkedHashSet<>();
            for (PlayerColor colour : PlayerColor.values()) {
                List<Cell> path = board.path(colour);
                assertEquals(finish + 1, path.size(), colour + " path reaches exactly the finish index on " + d);
                assertEquals(path.size(), new HashSet<>(path).size(), colour + " path never repeats a cell on " + d);
                for (int i = 1; i < path.size(); i++) {
                    assertTrue(path.get(i).touches(path.get(i - 1)),
                            colour + " path is continuous on " + d + " (" + path.get(i - 1) + " -> " + path.get(i) + ")");
                }
                for (Cell cell : path) {
                    assertTrue(cell.row() >= 0 && cell.col() >= 0 && cell.row() < board.size() && cell.col() < board.size(),
                            colour + " path stays inside the " + d + " grid (" + cell + ")");
                }
                Square start = board.square(path.get(0));
                assertEquals(SquareType.START, start.type(), colour + " starts on a START square on " + d);
                assertEquals(colour, start.owner(), colour + " owns its START square on " + d);
                assertTrue(start.isProtected(), colour + " START square is protected on " + d);
                assertTrue(starts.add(path.get(0)), colour + " has a START square of its own on " + d);
                for (int i = finish - 5; i <= finish; i++) {
                    Square home = board.square(path.get(i));
                    assertEquals(SquareType.HOME, home.type(), colour + " walks 6 HOME squares on " + d);
                    assertEquals(colour, home.owner(), colour + " only ever walks its OWN home path on " + d);
                    assertTrue(home.isProtected(), colour + " HOME squares are protected on " + d);
                }
                long ownArrows = path.stream().map(board::square)
                        .filter(s -> s.type() == SquareType.ARROW && s.owner() == colour).count();
                assertEquals((long) d.outerRings() + 1, ownArrows,
                        colour + " meets one arrow of its own per track change on " + d);
            }
        }
    }

    @Test
    void theFixedLayoutMatchesEveryLevel() {
        for (Difficulty d : Difficulty.values()) {
            Board board = BoardFactory.createLayout(d);
            assertEquals(expectedTrackCells(d), board.trackCells().size(), d + " track length");
            assertEquals(board.trackCells().size(), new HashSet<>(board.trackCells()).size(), d + " track cells are unique");
            assertEquals(4L, board.count(SquareType.START), d + " has one start square per colour");
            assertEquals(24L, board.count(SquareType.HOME), d + " has 4 x 6 home squares");
            assertEquals((long) d.arrowSquares(), board.count(SquareType.ARROW), d + " arrow squares");
        }
    }

    @Test
    void randomSquaresChangeEveryGameButNeverReplaceAFixedSquare() {
        for (Difficulty d : Difficulty.values()) {
            Set<String> layouts = new HashSet<>();
            for (long seed = 1; seed <= 40; seed++) {
                Board board = BoardFactory.create(d, new Random(seed));
                assertEquals((long) d.safeSquares(), board.count(SquareType.SAFE), d + " safe squares, seed " + seed);
                assertEquals((long) d.surpriseSquares(), board.count(SquareType.SURPRISE), d + " surprise squares, seed " + seed);
                for (QuestionLevel level : QuestionLevel.values()) {
                    assertEquals((long) d.questionsPerLevel(), board.countQuestions(level),
                            d + " " + level + " question squares, seed " + seed);
                }
                assertEquals(4L, board.count(SquareType.START), d + " start squares are never replaced, seed " + seed);
                assertEquals((long) d.arrowSquares(), board.count(SquareType.ARROW),
                        d + " arrow squares are never replaced, seed " + seed);
                assertEquals(24L, board.count(SquareType.HOME), d + " home squares are never replaced, seed " + seed);
                StringBuilder layout = new StringBuilder();
                for (Cell cell : board.trackCells()) {
                    layout.append(board.square(cell).type().ordinal());
                }
                layouts.add(layout.toString());
            }
            if (d.safeSquares() > 0) {
                assertTrue(layouts.size() > 1, d + " places its random squares differently between games");
            }
        }
    }

    @Test
    void surpriseWeightsCoverExactlyOneHundredPercent() {
        int total = 0;
        for (Surprise s : Surprise.values()) {
            assertTrue(s.weightPercent() > 0, s + " has a weight");
            total += s.weightPercent();
        }
        assertEquals(100, total, "the surprise weights add up to 100%");
        int[] counts = new int[Surprise.values().length];
        Random rng = new Random(5);
        for (int i = 0; i < 100_000; i++) {
            counts[Surprise.draw(rng).ordinal()]++;
        }
        for (Surprise s : Surprise.values()) {
            double percent = counts[s.ordinal()] / 1000.0;
            assertTrue(Math.abs(percent - s.weightPercent()) < 1.0,
                    s + " is drawn about " + s.weightPercent() + "% of the time (measured " + percent + "%)");
        }
    }
}
