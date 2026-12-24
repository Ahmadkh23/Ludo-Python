package com.eduludo.Model.ai;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.MoveOption;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Question;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The three computer levels (SRS FR-1.5, FR-7.2 – FR-7.5, FR-5.8). */
class AiLevelTest {

    private static Game game(Random rng, Difficulty d, PlayerColor... colors) {
        Game.Builder b = Game.builder().difficulty(d).random(rng)
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0));
        for (PlayerColor c : colors) {
            b.addPlayer(c.displayName(), c, true);
        }
        return b.build();
    }

    /** Plays the game to the end; each colour uses its own computer player. Returns the winner. */
    private static PlayerColor play(Game g, Map<PlayerColor, ComputerPlayer> seats, MoveCheck check) {
        int actions = 0;
        while (!g.isOver()) {
            ComputerPlayer ai = seats.get(g.currentPlayer().color());
            switch (g.phase()) {
                case WAITING_FOR_ROLL -> g.roll();
                case CHOOSING_MOVE -> {
                    MoveOption chosen = ai.chooseMove(g);
                    check.verify(g, ai, chosen);
                    g.choose(chosen);
                }
                case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
                case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
                case GAME_OVER -> { }
            }
            assertTrue(++actions < 200_000, "the game must end");
        }
        return g.finishOrder().get(0).color();
    }

    private interface MoveCheck {
        void verify(Game g, ComputerPlayer ai, MoveOption chosen);
    }

    @Test
    @DisplayName("FR-7.5 Hard wins at least 60% of 200 games against Easy")
    void hardBeatsEasyInAtLeast60PercentOf200Games() {
        int hardWins = 0;
        for (int i = 0; i < 200; i++) {
            Random rng = new Random(1000 + i);
            boolean hardIsRed = i % 2 == 0; // both sit first equally often
            ComputerPlayer hard = new ComputerPlayer(rng, AiLevel.HARD);
            ComputerPlayer easy = new ComputerPlayer(rng, AiLevel.EASY);
            Game g = game(rng, Difficulty.EASY, PlayerColor.RED, PlayerColor.YELLOW);
            PlayerColor winner = play(g, Map.of(PlayerColor.RED, hardIsRed ? hard : easy,
                    PlayerColor.YELLOW, hardIsRed ? easy : hard), (x, y, z) -> { });
            if ((winner == PlayerColor.RED) == hardIsRed) {
                hardWins++;
            }
        }
        assertTrue(hardWins >= 120, "Hard won " + hardWins + " of 200 games");
    }

    @Test
    @DisplayName("FR-7.2 Easy picks a random legal move (different choices in the same kind of position)")
    void easyPlaysRandomLegalMoves() {
        Set<Integer> picked = new HashSet<>();
        Random rng = new Random(5);
        ComputerPlayer easy = new ComputerPlayer(rng, AiLevel.EASY);
        Game g = game(rng, Difficulty.MEDIUM, PlayerColor.RED, PlayerColor.GREEN);
        play(g, Map.of(PlayerColor.RED, easy, PlayerColor.GREEN, easy), (game, ai, chosen) -> {
            assertTrue(game.options().contains(chosen), "a legal move");
            if (game.options().size() == 4 && chosen.kind() == MoveOption.Kind.ENTER) {
                picked.add(chosen.piece().number());
            }
        });
        assertTrue(picked.size() > 1, "not always the same token: " + picked);
    }

    @Test
    @DisplayName("FR-7.3 Medium always takes the move highest in its priority list")
    void mediumFollowsItsPriorityList() {
        Random rng = new Random(6);
        ComputerPlayer medium = new ComputerPlayer(rng, AiLevel.MEDIUM);
        Game g = game(rng, Difficulty.HARD, PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW);
        play(g, Map.of(PlayerColor.RED, medium, PlayerColor.GREEN, medium, PlayerColor.YELLOW, medium),
                (game, ai, chosen) -> {
                    int best = game.options().stream().mapToInt(o -> ComputerPlayer.priority(game, o)).min()
                            .orElseThrow();
                    assertEquals(best, ComputerPlayer.priority(game, chosen), "highest priority first");
                    if (best == 0) {
                        assertTrue(game.wouldCapture(chosen), "a capture comes first");
                    }
                });
    }

    @Test
    @DisplayName("FR-7.4 Hard always takes a move with the highest score")
    void hardTakesTheBestScoredMove() {
        Random rng = new Random(7);
        ComputerPlayer hard = new ComputerPlayer(rng, AiLevel.HARD);
        Game g = game(rng, Difficulty.MEDIUM, PlayerColor.RED, PlayerColor.GREEN);
        play(g, Map.of(PlayerColor.RED, hard, PlayerColor.GREEN, hard), (game, ai, chosen) -> {
            int best = game.options().stream().mapToInt(o -> ComputerPlayer.score(game, o)).max().orElseThrow();
            assertEquals(best, ComputerPlayer.score(game, chosen), "the highest score");
        });
    }

    @Test
    @DisplayName("FR-5.8 the levels answer 50 / 70 / 90 % of the questions correctly")
    void theLevelsHaveTheirAnswerAccuracy() {
        assertEquals(0.5, AiLevel.EASY.answerAccuracy());
        assertEquals(0.7, AiLevel.MEDIUM.answerAccuracy());
        assertEquals(0.9, AiLevel.HARD.answerAccuracy());
        assertEquals("Hard", AiLevel.HARD.toString(), "shown in the setup list");
    }
}
