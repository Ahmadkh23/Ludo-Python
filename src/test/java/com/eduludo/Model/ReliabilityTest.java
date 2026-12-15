package com.eduludo.Model;

import com.eduludo.Model.ai.AiLevel;
import com.eduludo.Model.ai.ComputerPlayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SRS NFR-05: no unhandled error in 50 complete test games (at least 15 per difficulty; 2, 3 and 4 seats; all
 * Surprise events). The games are played by the computer at all three levels through the real game model.
 */
class ReliabilityTest {

    private static final PlayerColor[] COLOURS = PlayerColor.values();

    @Test
    @DisplayName("NFR-05 50 complete games (17/17/16 per level, 2-4 seats, every Surprise) end without an error")
    void fiftyCompleteGamesEndWithoutAnError() {
        Set<Surprise> seen = EnumSet.noneOf(Surprise.class);
        int[] perLevel = new int[Difficulty.values().length];
        Set<Integer> seats = new java.util.HashSet<>();
        for (int i = 0; i < 50; i++) {
            Difficulty d = Difficulty.values()[i % 3];
            int n = 2 + i % 3;
            long seed = 5000 + i;
            assertDoesNotThrow(() -> play(d, n, seed, seen), "game " + i + " (" + d + ", " + n + " seats)");
            perLevel[d.ordinal()]++;
            seats.add(n);
        }
        for (int count : perLevel) {
            assertTrue(count >= 15, "at least 15 games per difficulty");
        }
        assertEquals(Set.of(2, 3, 4), seats);
        assertEquals(EnumSet.allOf(Surprise.class), seen, "every Surprise event happened");
    }

    private static void play(Difficulty d, int seats, long seed, Set<Surprise> seen) {
        Random rng = new Random(seed);
        Game.Builder b = Game.builder().difficulty(d).random(rng).aiLevel(AiLevel.values()[(int) (seed % 3)])
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0));
        for (int s = 0; s < seats; s++) {
            b.addPlayer("P" + s, COLOURS[s], true);
        }
        Game g = b.build();
        g.addListener((game, event) -> {
            if (event.type() == GameEvent.Type.SURPRISE && game.lastSurprise() != null) {
                seen.add(game.lastSurprise());
            }
        });
        ComputerPlayer ai = new ComputerPlayer(rng, AiLevel.values()[(int) (seed % 3)]);
        g.start();
        int actions = 0;
        while (!g.isOver()) {
            switch (g.phase()) {
                case WAITING_FOR_ROLL -> g.roll();
                case CHOOSING_MOVE -> g.choose(ai.chooseMove(g));
                case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
                case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
                default -> throw new IllegalStateException("unexpected phase " + g.phase());
            }
            if (++actions > 200_000) {
                throw new IllegalStateException("the game did not end");
            }
        }
        assertTrue(g.finishOrder().size() >= seats - 1, "a full ranking");
    }
}
