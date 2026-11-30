package com.eduludo.Model;

import com.eduludo.Model.ai.ComputerPlayer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Plays complete games on every level and with every player count, and checks the rules of the
 * specification after <em>every single action</em> rather than only at the end. A rule that breaks
 * once in a few hundred games shows up here, where a fixed scenario would miss it.
 */
public class GameInvariantTest {

    private static final QuestionProvider QUESTIONS =
            level -> new Question(1, level, "topic", "question?", List.of("a", "b", "c", "d"), 0);

    /** Every rule that must hold at all times, whatever the game has just done. */
    private static void checkInvariants(Game game, int playerCount, String where) {
        int finish = game.board().finishIndex();
        int pieces = 0;
        for (Player player : game.players()) {
            long finished = 0;
            for (Piece piece : player.pieces()) {
                pieces++;
                assertTrue(piece.position() >= Piece.IN_CASTLE && piece.position() <= finish,
                        where + ": a piece stays between its castle and the finish (" + piece.position() + ")");
                if (piece.isFinished()) {
                    finished++;
                }
                if (!piece.isInCastle()) {
                    Square square = game.board().square(game.cellOf(piece));
                    if (square.type() == SquareType.HOME) {
                        assertEquals(player.color(), square.owner(),
                                where + ": a piece is only ever on its own home path");
                    }
                }
            }
            assertEquals(finished, player.finishedPieces(), where + ": finishedPieces() matches the pieces");
            assertEquals(finished == Player.PIECES_PER_PLAYER, player.hasFinished(),
                    where + ": hasFinished() matches the pieces");
        }
        assertEquals(playerCount * Player.PIECES_PER_PLAYER, pieces, where + ": no piece is lost or duplicated");
        assertEquals(game.finishOrder().size(), new HashSet<>(game.finishOrder()).size(),
                where + ": a player is ranked only once");
        assertTrue(game.consecutiveSixes() >= 0 && game.consecutiveSixes() <= 2,
                where + ": a third 6 in a row is always cancelled (" + game.consecutiveSixes() + ")");

        switch (game.phase()) {
            case WAITING_FOR_ROLL -> {
                assertTrue(game.options().isEmpty(), where + ": no stale move is offered before the roll");
                assertTrue(!game.currentPlayer().hasFinished(), where + ": a player who finished is never asked to roll");
            }
            case CHOOSING_MOVE -> assertTrue(!game.options().isEmpty(),
                    where + ": the player is only asked to choose when a legal move exists");
            case ANSWERING_QUESTION -> {
                assertTrue(game.pendingQuestion() != null, where + ": a question is waiting");
                assertTrue(game.pendingPiece() != null, where + ": the piece that asked it is known");
            }
            case CHOOSING_OPPONENT -> {
                assertTrue(!game.opponentCandidates().isEmpty(), where + ": Sabotage offers at least one piece");
                for (Piece candidate : game.opponentCandidates()) {
                    assertTrue(candidate.owner() != game.currentPlayer(),
                            where + ": Sabotage only offers an opponent's pieces");
                }
            }
            case GAME_OVER -> assertEquals(playerCount, game.finishOrder().size(),
                    where + ": the finishing order holds every player");
        }
        checkDoubleBlocks(game, where);
    }

    /** Two pieces of one colour block the square; an opponent can only share it where nobody can be captured. */
    private static void checkDoubleBlocks(Game game, String where) {
        Map<Cell, Map<PlayerColor, Integer>> occupants = new HashMap<>();
        for (Player player : game.players()) {
            for (Piece piece : player.pieces()) {
                if (!piece.isInCastle() && !piece.isFinished()) {
                    occupants.computeIfAbsent(game.cellOf(piece), cell -> new EnumMap<>(PlayerColor.class))
                            .merge(player.color(), 1, Integer::sum);
                }
            }
        }
        for (Map.Entry<Cell, Map<PlayerColor, Integer>> entry : occupants.entrySet()) {
            boolean block = entry.getValue().values().stream().anyMatch(count -> count >= 2);
            if (block && entry.getValue().size() > 1) {
                assertTrue(game.board().square(entry.getKey()).isProtected(),
                        where + ": an opponent shares a square with a double block only where it is protected ("
                                + entry.getKey() + ")");
            }
        }
    }

    @Test
    void theRulesHoldAfterEveryActionOfCompleteGames() {
        int played = 0;
        for (Difficulty difficulty : Difficulty.values()) {
            for (int playerCount = 2; playerCount <= Game.Builder.MAX_PLAYERS; playerCount++) {
                for (long seed = 1; seed <= 6; seed++) {
                    Random rng = new Random(seed * 1009L + playerCount * 17L + difficulty.ordinal());
                    Game.Builder builder = Game.builder().difficulty(difficulty).random(rng).questions(QUESTIONS);
                    for (int i = 0; i < playerCount; i++) {
                        builder.addPlayer("P" + (i + 1), PlayerColor.values()[i], true);
                    }
                    Game game = builder.build();
                    ComputerPlayer ai = new ComputerPlayer(rng);
                    String where = difficulty + " with " + playerCount + " players, seed " + seed;
                    checkInvariants(game, playerCount, where + " (before the first roll)");
                    int actions = 0;
                    while (!game.isOver()) {
                        switch (game.phase()) {
                            case WAITING_FOR_ROLL -> game.roll();
                            case CHOOSING_MOVE -> {
                                MoveOption move = ai.chooseMove(game);
                                assertTrue(game.options().contains(move), where + ": the chosen move is a legal one");
                                game.choose(move);
                            }
                            case ANSWERING_QUESTION -> game.answer(ai.chooseAnswer(game.pendingQuestion()));
                            case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
                            case GAME_OVER -> { }
                        }
                        checkInvariants(game, playerCount, where);
                        assertTrue(++actions < 200_000, where + ": the game ends");
                    }
                    checkInvariants(game, playerCount, where + " (after the last move)");
                    played++;
                }
            }
        }
        assertEquals(Difficulty.values().length * 3 * 6, played, "every level and player count was played");
    }

    @Test
    void aGameRecordAlwaysRanksEveryPlayerOnce() {
        for (Difficulty difficulty : Difficulty.values()) {
            for (int playerCount = 2; playerCount <= Game.Builder.MAX_PLAYERS; playerCount++) {
                Random rng = new Random(77L + playerCount + difficulty.ordinal());
                Game.Builder builder = Game.builder().difficulty(difficulty).random(rng).questions(QUESTIONS);
                for (int i = 0; i < playerCount; i++) {
                    builder.addPlayer("Player " + (i + 1), PlayerColor.values()[i], true);
                }
                Game game = builder.build();
                ComputerPlayer ai = new ComputerPlayer(rng);
                while (!game.isOver()) {
                    switch (game.phase()) {
                        case WAITING_FOR_ROLL -> game.roll();
                        case CHOOSING_MOVE -> game.choose(ai.chooseMove(game));
                        case ANSWERING_QUESTION -> game.answer(ai.chooseAnswer(game.pendingQuestion()));
                        case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
                        case GAME_OVER -> { }
                    }
                }
                GameRecord record = game.toRecord();
                assertEquals(playerCount, record.ranking().size(), "the record ranks every player");
                List<Integer> places = new ArrayList<>();
                for (GameRecord.RankedPlayer ranked : record.ranking()) {
                    places.add(ranked.place());
                }
                for (int place = 1; place <= playerCount; place++) {
                    assertTrue(places.contains(place), "place " + place + " is given out");
                }
                assertEquals(playerCount, new HashSet<>(places).size(), "no two players share a place");
                assertEquals(record.ranking().get(0).name(), record.winnerName(), "the winner is the first place");
                assertTrue(record.durationSeconds() >= 0, "the duration is never negative");
            }
        }
    }
}
