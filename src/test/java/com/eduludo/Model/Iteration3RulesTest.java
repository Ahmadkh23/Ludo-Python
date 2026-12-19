package com.eduludo.Model;

import com.eduludo.Model.ai.AiLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Game rules added in Iteration 3 (SRS FR-1.5, FR-1.6, FR-6.5). */
class Iteration3RulesTest {

    private ScriptedDice normal;

    private Game twoPlayers(Game.Builder extra) {
        normal = new ScriptedDice(6, "Normal");
        return extra.board(BoardFactory.createLayout(Difficulty.EASY)).normalDie(normal).multiplierDie(null)
                .random(new Random(1)).clock(() -> 0L)
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
    }

    @Test
    @DisplayName("FR-6.5 two 'lose a turn' surprises make the player miss two turns")
    void twoLostTurnsAreBothMissed() {
        Game g = twoPlayers(Game.builder());
        Player red = g.players().get(0);
        Player green = g.players().get(1);
        g.surpriseLoseNextTurn(red);
        g.surpriseLoseNextTurn(red);
        assertEquals(2, red.turnsToMiss(), "the misses add up");
        normal.then(2, 2, 2);
        g.roll(); // red: no piece out, the turn passes to green
        assertEquals(green, g.currentPlayer());
        g.roll(); // green: no move; red misses one turn -> green again
        assertEquals(green, g.currentPlayer(), "first missed turn");
        assertEquals(1, red.turnsToMiss());
        g.roll(); // red misses the second turn -> green again
        assertEquals(green, g.currentPlayer(), "second missed turn");
        assertFalse(red.isSkipNextTurn(), "both misses used up");
    }

    @Test
    @DisplayName("FR-6.5 the missed turns still owed are kept in a saved game")
    void missedTurnsSurviveSaveAndResume() {
        Game g = Game.builder().difficulty(Difficulty.EASY).aiLevel(AiLevel.HARD).random(new Random(1))
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
        g.surpriseLoseNextTurn(g.players().get(1));
        g.surpriseLoseNextTurn(g.players().get(1));
        g.surpriseLoseNextTurn(g.players().get(1));
        GameSnapshot snap = g.createSnapshot();
        assertEquals(3, snap.players().get(1).turnsToMiss());
        assertEquals(AiLevel.HARD, snap.aiLevel(), "FR-1.5 the computer level is saved");
        Game back = Game.restore(snap, null, new Random(2), () -> 0L);
        assertEquals(3, back.players().get(1).turnsToMiss());
        assertEquals(AiLevel.HARD, back.aiLevel());
    }

    @Test
    @DisplayName("FR-6.5 a save of Iteration 2 (only a yes/no flag) resumes with one missed turn")
    void anOldSaveWithTheFlagOnlyMissesOneTurn() {
        GameSnapshot.PlayerState old = new GameSnapshot.PlayerState("A", PlayerColor.RED, false, true,
                List.of(-1, -1, -1, -1));
        assertEquals(1, old.turnsToMiss());
        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot.PlayerState("A", PlayerColor.RED, false,
                false, List.of(-1, -1, -1, -1), -1), "negative count refused");
    }

    @Test
    @DisplayName("FR-5.7 a token triggers the same question square only once per roll")
    void theSameSquareIsTriggeredOnlyOncePerRoll() {
        Board b = BoardFactory.createLayout(Difficulty.EASY);
        b.square(b.path(PlayerColor.RED).get(10)).makeQuestion(QuestionLevel.EASY);
        b.square(b.path(PlayerColor.RED).get(11)).makeQuestion(QuestionLevel.EASY);
        normal = new ScriptedDice(6, "Normal").then(1, 1, 1);
        Game g = Game.builder().board(b).normalDie(normal).multiplierDie(null).random(new Random(1)).clock(() -> 0L)
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0))
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
        Piece p = g.players().get(0).piece(1);
        p.setPosition(9);
        g.roll();
        g.chooseMoveFor(p);                 // lands on the question at 10
        assertEquals(Phase.ANSWERING_QUESTION, g.phase());
        g.answer(0);                        // correct: +1 -> question at 11
        assertEquals(Phase.ANSWERING_QUESTION, g.phase(), "a different square still asks");
        g.answer(1);                        // wrong: -1 -> back on 10, already used this roll
        assertEquals(10, p.position());
        assertEquals(g.players().get(1), g.currentPlayer(), "no second question on square 10: the turn ends");

        g.roll();                           // Green: no move
        g.roll();                           // a new roll of Red: the square works again
        assertEquals(Phase.CHOOSING_MOVE, g.phase());
    }

    @Test
    @DisplayName("FR-1.6 a new game starts with a random player; every seat can start")
    void theFirstPlayerIsDrawnAtRandom() {
        Set<PlayerColor> starters = EnumSet.noneOf(PlayerColor.class);
        for (long seed = 0; seed < 60; seed++) {
            Game g = Game.builder().random(new Random(seed)).randomFirstPlayer()
                    .addPlayer("A", PlayerColor.RED, false).addPlayer("B", PlayerColor.GREEN, false)
                    .addPlayer("C", PlayerColor.YELLOW, false).addPlayer("D", PlayerColor.BLUE, false).build();
            starters.add(g.currentPlayer().color());
        }
        assertEquals(EnumSet.allOf(PlayerColor.class), starters);
    }

    @Test
    @DisplayName("FR-1.5 the computer level is Medium unless one is chosen")
    void theComputerLevelDefaultsToMedium() {
        assertEquals(AiLevel.MEDIUM, twoPlayers(Game.builder()).aiLevel());
        assertTrue(twoPlayers(Game.builder().aiLevel(AiLevel.EASY)).aiLevel() == AiLevel.EASY);
    }

    @Test
    @DisplayName("FR-8.4 time while the game is paused (Quit or Rules dialog open) is not play time")
    void pausedTimeIsNotPlayTime() {
        long[] now = {0};
        Game game = Game.builder().difficulty(Difficulty.EASY).random(new Random(3)).clock(() -> now[0])
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0))
                .addPlayer("Dana", PlayerColor.RED, false).addPlayer("Omar", PlayerColor.BLUE, false).build();
        now[0] = 60_000;
        assertEquals(60, game.elapsedSeconds());
        game.pauseClock();
        now[0] = 600_000;                                   // 9 minutes in the dialog
        assertEquals(60, game.elapsedSeconds(), "the clock stands still while paused");
        assertTrue(game.isClockPaused());
        game.resumeClock();
        now[0] = 630_000;
        assertEquals(90, game.elapsedSeconds(), "60 s before + 30 s after the pause");
        assertEquals(90, game.createSnapshot().elapsedSeconds(), "a save stores only the play time");
    }
}
