package com.eduludo.Model;

import com.eduludo.Model.ai.ComputerPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Iteration 2, F1: save and resume (Memento pattern) - Game is the originator, GameSnapshot the memento. */
class GameSnapshotTest {

    private static final QuestionProvider QUESTIONS =
            level -> new Question(1, level, "Topic", "Question", List.of("a", "b", "c", "d"), 0);

    private final long[] now = {1_700_000_000_000L};
    private final LongSupplier clock = () -> now[0];

    private Game newGame(Difficulty level, long seed) {
        return Game.builder().difficulty(level).questions(QUESTIONS).random(new Random(seed)).clock(clock)
                .addPlayer("Alice", PlayerColor.RED, false)
                .addPlayer("Bob", PlayerColor.GREEN, true)
                .addPlayer("Carol", PlayerColor.BLUE, false)
                .build();
    }

    /** Plays whole actions with the computer player until {@code actions} were made, stopping between turns. */
    private static void play(Game game, ComputerPlayer ai, int actions) {
        for (int i = 0; i < actions || game.phase() != Phase.WAITING_FOR_ROLL; i++) {
            if (game.isOver()) {
                return;
            }
            switch (game.phase()) {
                case WAITING_FOR_ROLL -> game.roll();
                case CHOOSING_MOVE -> game.choose(ai.chooseMove(game));
                case ANSWERING_QUESTION -> game.answer(ai.chooseAnswer(game.pendingQuestion()));
                case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
                default -> throw new IllegalStateException("unexpected phase " + game.phase());
            }
        }
    }

    @Test
    void aRestoredGameHasExactlyTheStateThatWasSaved() {
        Game game = newGame(Difficulty.MEDIUM, 11);
        play(game, new ComputerPlayer(new Random(5)), 120);
        now[0] += 95_000;
        GameSnapshot saved = game.createSnapshot();

        now[0] += 3_600_000; // the players come back an hour later
        Game resumed = Game.restore(saved, QUESTIONS, new Random(1), clock);

        assertEquals(saved, resumed.createSnapshot(), "same pieces, board, turn, flags and play time");
        assertTrue(resumed.isResumed(), "marked as resumed");
        assertEquals(game.currentPlayer().name(), resumed.currentPlayer().name(), "same player to roll");
        for (Square s : game.board().squares()) {
            Square r = resumed.board().square(s.cell());
            assertEquals(s.type(), r.type(), "same square type at " + s.cell());
            assertEquals(s.questionLevel(), r.questionLevel(), "same question level at " + s.cell());
        }
    }

    @Test
    void theTimerContinuesFromTheSavedPlayTimeAndTheStartDateIsKept() {
        Game game = newGame(Difficulty.EASY, 3);
        now[0] += 125_000;
        GameSnapshot saved = game.createSnapshot();
        assertEquals(125, saved.elapsedSeconds(), "play time saved");

        now[0] += 86_400_000; // resumed the next day
        Game resumed = Game.restore(saved, null, new Random(1), clock);
        assertEquals(125, resumed.elapsedSeconds(), "the pause does not count");
        now[0] += 10_000;
        assertEquals(135, resumed.elapsedSeconds(), "and the timer runs on");
        assertEquals(saved.startedAtMillis(), resumed.createSnapshot().startedAtMillis(), "original start kept");
    }

    @Test
    void aGameCanOnlyBeSavedBetweenTurns() {
        Game game = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(6)).clock(clock)
                .addPlayer("Alice", PlayerColor.RED, false).addPlayer("Bob", PlayerColor.GREEN, false).build();
        assertTrue(game.canSave(), "before the roll");
        game.roll();
        assertEquals(Phase.CHOOSING_MOVE, game.phase(), "a 6 gives a move");
        assertFalse(game.canSave(), "not in the middle of a turn");
        assertThrows(IllegalStateException.class, game::createSnapshot, "snapshot refused mid-turn");
    }

    @Test
    void aResumedGameCanBePlayedToTheEnd() {
        Game game = newGame(Difficulty.HARD, 21);
        ComputerPlayer ai = new ComputerPlayer(new Random(8));
        play(game, ai, 200);
        Game resumed = Game.restore(game.createSnapshot(), QUESTIONS, new Random(2), clock);
        play(resumed, ai, 200_000);
        assertTrue(resumed.isOver(), "the resumed game reaches game over");
        assertEquals(3, resumed.toRecord().ranking().size(), "everyone is ranked");
    }

    @Test
    void finishedPlayersAndTheirOrderAreRestored() {
        Game game = newGame(Difficulty.EASY, 4);
        GameSnapshot base = game.createSnapshot();
        int finish = game.board().finishIndex();
        List<GameSnapshot.PlayerState> seats = new ArrayList<>(base.players());
        GameSnapshot.PlayerState first = seats.get(0);
        seats.set(0, new GameSnapshot.PlayerState(first.name(), first.color(), first.computer(), false,
                List.of(finish, finish, finish, finish)));
        GameSnapshot.PlayerState second = seats.get(1);
        seats.set(1, new GameSnapshot.PlayerState(second.name(), second.color(), second.computer(), true,
                List.of(-1, 0, 5, finish)));
        GameSnapshot edited = new GameSnapshot(1, base.difficulty(), base.startedAtMillis(), 60, 1, 2, true, false,
                false, seats, List.of(first.color()), base.specialSquares());

        Game resumed = Game.restore(edited, null, new Random(1), clock);
        assertEquals(List.of(resumed.players().get(0)), resumed.finishOrder(), "finishing order");
        assertEquals(1, resumed.players().indexOf(resumed.currentPlayer()), "current player");
        assertEquals(2, resumed.consecutiveSixes(), "sixes in a row");
        assertTrue(resumed.players().get(1).isSkipNextTurn(), "lost turn kept");
        assertEquals(5, resumed.players().get(1).piece(3).position(), "piece position");
    }

    @Test
    void aDamagedSnapshotIsRefused() {
        Game game = newGame(Difficulty.MEDIUM, 9);
        GameSnapshot ok = game.createSnapshot();

        GameSnapshot wrongVersion = new GameSnapshot(99, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), ok.finishOrder(), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(wrongVersion, QUESTIONS, new Random(), clock), "unknown version");

        Cell start = game.board().path(PlayerColor.RED).get(0);
        List<GameSnapshot.SpecialSquare> onStart = new ArrayList<>(ok.specialSquares());
        onStart.add(new GameSnapshot.SpecialSquare(start.row(), start.col(), SquareType.SAFE, null));
        GameSnapshot badSquare = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), ok.finishOrder(), onStart);
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(badSquare, QUESTIONS, new Random(), clock), "special square on a START square");

        GameSnapshot notFinished = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), List.of(PlayerColor.RED), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(notFinished, QUESTIONS, new Random(), clock), "finish order without finished pieces");

        GameSnapshot.PlayerState p = ok.players().get(0);
        List<GameSnapshot.PlayerState> farAway = new ArrayList<>(ok.players());
        farAway.set(0, new GameSnapshot.PlayerState(p.name(), p.color(), p.computer(), false, List.of(-1, -1, -1, 9999)));
        GameSnapshot badPosition = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, farAway, ok.finishOrder(), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(badPosition, QUESTIONS, new Random(), clock), "position beyond the finish");

        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot(1, Difficulty.EASY, 0, 0, 5, 0, false,
                false, false, ok.players(), List.of(), List.of()), "current player out of range");
        assertThrows(IllegalArgumentException.class,
                () -> new GameSnapshot.SpecialSquare(1, 1, SquareType.QUESTION, null), "question without level");
        assertThrows(IllegalArgumentException.class,
                () -> new GameSnapshot.SpecialSquare(1, 1, SquareType.START, null), "START is never random");
    }

    @Test
    void theSnapshotIsACopyThatLaterMovesDoNotChange() {
        Game game = newGame(Difficulty.EASY, 2);
        GameSnapshot saved = game.createSnapshot();
        play(game, new ComputerPlayer(new Random(4)), 60);
        assertNotEquals(saved, game.createSnapshot(), "the game moved on");
        Game resumed = Game.restore(saved, null, new Random(1), clock);
        assertEquals(saved.players(), resumed.createSnapshot().players(), "the memento kept the old positions");
    }

    @Test
    void theStartMessageSaysTheGameWasResumed() {
        Game game = newGame(Difficulty.EASY, 5);
        Game resumed = Game.restore(game.createSnapshot(), null, new Random(1), clock);
        List<String> log = new ArrayList<>();
        resumed.addListener((g, e) -> log.add(e.message()));
        resumed.start();
        assertTrue(log.get(0).startsWith("Saved game resumed"), log.get(0));
    }
}
