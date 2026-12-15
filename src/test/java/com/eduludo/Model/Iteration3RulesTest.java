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
}
