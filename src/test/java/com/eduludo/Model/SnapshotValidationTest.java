package com.eduludo.Model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Memento: {@link Game#restore} refuses a save file that describes a state no real game can reach
 * (the file was edited by hand), instead of continuing with it.
 */
class SnapshotValidationTest {

    private static final QuestionProvider QUESTIONS =
            level -> new Question(1, level, "Topic", "Question", List.of("a", "b", "c", "d"), 0);

    private final Game game = Game.builder().difficulty(Difficulty.MEDIUM).questions(QUESTIONS).random(new Random(7))
            .addPlayer("Alice", PlayerColor.RED, false)
            .addPlayer("Bob", PlayerColor.GREEN, false)
            .addPlayer("Carol", PlayerColor.BLUE, false)
            .build();
    private final GameSnapshot valid = game.createSnapshot();

    private static GameSnapshot copy(GameSnapshot s, int sixes, List<GameSnapshot.PlayerState> players,
                                     List<GameSnapshot.SpecialSquare> squares) {
        return new GameSnapshot(s.version(), s.difficulty(), s.startedAtMillis(), s.elapsedSeconds(), s.currentPlayer(),
                sixes, s.extraTurnOwed(), s.bonusRollPending(), s.bonusRollActive(), players, s.finishOrder(), squares);
    }

    private static GameSnapshot.PlayerState at(GameSnapshot.PlayerState p, int... positions) {
        List<Integer> list = new ArrayList<>();
        for (int pos : positions) {
            list.add(pos);
        }
        return new GameSnapshot.PlayerState(p.name(), p.color(), p.computer(), p.skipNextTurn(), list);
    }

    private void refused(GameSnapshot snapshot, String why) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Game.restore(snapshot, QUESTIONS, new Random(1), System::currentTimeMillis), why);
        assertTrue(e.getMessage() != null && !e.getMessage().isBlank(), "a reason is given");
    }

    @Test
    void theUnchangedSnapshotIsAccepted() {
        assertEquals(valid, Game.restore(valid, QUESTIONS, new Random(1), System::currentTimeMillis).createSnapshot());
    }

    @Test
    void aFinishedPlayerMustBeInTheFinishingOrder() {
        int finish = game.board().finishIndex();
        List<GameSnapshot.PlayerState> players = new ArrayList<>(valid.players());
        players.set(1, at(players.get(1), finish, finish, finish, finish));
        refused(copy(valid, 0, players, valid.specialSquares()), "Bob finished but is not in the finishing order");
    }

    @Test
    void theBoardMustHaveTheSquaresOfItsLevel() {
        List<GameSnapshot.SpecialSquare> noQuestions = valid.specialSquares().stream()
                .filter(s -> s.type() != SquareType.QUESTION).toList();
        refused(copy(valid, 0, valid.players(), noQuestions), "a Medium board without question squares");
        List<GameSnapshot.SpecialSquare> twice = new ArrayList<>(valid.specialSquares());
        twice.set(1, twice.get(0));
        refused(copy(valid, 0, valid.players(), twice), "two special squares on one cell");
    }

    @Test
    void thereAreAtMostTwoSixesInARow() {
        refused(copy(valid, 3, valid.players(), valid.specialSquares()), "a third six ends the turn");
        refused(copy(valid, -1, valid.players(), valid.specialSquares()), "negative");
    }

    @Test
    void twoPlayersCannotShareAnUnprotectedSquare() {
        Board board = game.board();
        List<Cell> red = board.path(PlayerColor.RED);
        List<Cell> green = board.path(PlayerColor.GREEN);
        for (int i = 0; i < red.size(); i++) {
            Square square = board.square(red.get(i));
            int j = green.indexOf(red.get(i));
            if (j >= 0 && !square.isProtected()) {
                List<GameSnapshot.PlayerState> players = new ArrayList<>(valid.players());
                players.set(0, at(players.get(0), i, -1, -1, -1));
                players.set(1, at(players.get(1), j, -1, -1, -1));
                refused(copy(valid, 0, players, valid.specialSquares()), "Alice and Bob on one regular square");
                return;
            }
        }
        throw new AssertionError("no shared regular square found");
    }
}
