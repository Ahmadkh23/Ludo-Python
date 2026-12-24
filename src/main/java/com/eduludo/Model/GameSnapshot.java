package com.eduludo.Model;

import java.util.List;
import java.util.Objects;

/**
 * Memento pattern: a frozen copy of everything needed to continue an interrupted game later.
 * <p>
 * Roles:
 * <ul>
 *   <li><b>Originator</b> - {@link Game}: {@link Game#createSnapshot()} makes a snapshot of its own state,
 *       and {@link Game#restore(GameSnapshot, QuestionProvider, java.util.Random, java.util.function.LongSupplier)}
 *       builds a game that continues exactly from it.</li>
 *   <li><b>Memento</b> - this record. It is immutable, so a stored snapshot can never change by accident,
 *       and the game's private fields stay private: nobody else needs to know how the game keeps its state.</li>
 *   <li><b>Caretaker</b> - {@code persistence.SavedGameRepository}: keeps the snapshot (on disk, as JSON)
 *       without looking inside it or changing it.</li>
 * </ul>
 * A game can only be saved between turns ({@link Phase#WAITING_FOR_ROLL}), so a snapshot never holds a rolled die,
 * an open question or a half-finished surprise.
 *
 * @param version        format version, so older save files can be recognised
 * @param difficulty     game level
 * @param startedAtMillis when the game was first started (kept for the history entry)
 * @param elapsedSeconds play time so far; the timer continues from here
 * @param currentPlayer  index of the player whose turn it is
 * @param consecutiveSixes sixes rolled in a row by the current player
 * @param extraTurnOwed  the current player still gets another roll for a 6
 * @param bonusRollPending a surprise granted a bonus roll that has not started yet
 * @param bonusRollActive the next roll is the UltraBoost bonus roll
 * @param players        every seat in turn order, with the position of each piece
 * @param finishOrder    colours of the players that already finished, in order
 * @param specialSquares the randomly placed SAFE, QUESTION and SURPRISE squares of this board
 * @param aiLevel        strength of the computer players (Iteration 3); saves without it resume at Medium
 * @param askedQuestionIds ids of the questions already asked in this game since its last full round of a level
 *                       (Iteration 3), so a resumed game does not ask them again; saves without it start empty
 * @param questionHelp   question time limit and 50:50, with the players who used theirs; saves without it have none
 */
public record GameSnapshot(int version, Difficulty difficulty, long startedAtMillis, long elapsedSeconds,
                           int currentPlayer, int consecutiveSixes, boolean extraTurnOwed, boolean bonusRollPending,
                           boolean bonusRollActive, List<PlayerState> players, List<PlayerColor> finishOrder,
                           List<SpecialSquare> specialSquares, com.eduludo.Model.ai.AiLevel aiLevel,
                           List<Integer> askedQuestionIds, QuestionHelp questionHelp) {

    public static final int CURRENT_VERSION = 1;

    /** A snapshot in which no question was asked yet (the form of games saved before the asked list was kept). */
    public GameSnapshot(int version, Difficulty difficulty, long startedAtMillis, long elapsedSeconds,
                        int currentPlayer, int consecutiveSixes, boolean extraTurnOwed, boolean bonusRollPending,
                        boolean bonusRollActive, List<PlayerState> players, List<PlayerColor> finishOrder,
                        List<SpecialSquare> specialSquares, com.eduludo.Model.ai.AiLevel aiLevel) {
        this(version, difficulty, startedAtMillis, elapsedSeconds, currentPlayer, consecutiveSixes, extraTurnOwed,
                bonusRollPending, bonusRollActive, players, finishOrder, specialSquares, aiLevel, List.of());
    }

    /** A snapshot without question help (the form of games saved before Assignment 7). */
    public GameSnapshot(int version, Difficulty difficulty, long startedAtMillis, long elapsedSeconds,
                        int currentPlayer, int consecutiveSixes, boolean extraTurnOwed, boolean bonusRollPending,
                        boolean bonusRollActive, List<PlayerState> players, List<PlayerColor> finishOrder,
                        List<SpecialSquare> specialSquares, com.eduludo.Model.ai.AiLevel aiLevel,
                        List<Integer> askedQuestionIds) {
        this(version, difficulty, startedAtMillis, elapsedSeconds, currentPlayer, consecutiveSixes, extraTurnOwed,
                bonusRollPending, bonusRollActive, players, finishOrder, specialSquares, aiLevel, askedQuestionIds,
                QuestionHelp.NONE);
    }

    /** A snapshot with Medium computer players (the level of games saved before Iteration 3). */
    public GameSnapshot(int version, Difficulty difficulty, long startedAtMillis, long elapsedSeconds,
                        int currentPlayer, int consecutiveSixes, boolean extraTurnOwed, boolean bonusRollPending,
                        boolean bonusRollActive, List<PlayerState> players, List<PlayerColor> finishOrder,
                        List<SpecialSquare> specialSquares) {
        this(version, difficulty, startedAtMillis, elapsedSeconds, currentPlayer, consecutiveSixes, extraTurnOwed,
                bonusRollPending, bonusRollActive, players, finishOrder, specialSquares,
                com.eduludo.Model.ai.AiLevel.MEDIUM);
    }

    public GameSnapshot {
        Objects.requireNonNull(difficulty, "difficulty");
        if (aiLevel == null) {
            aiLevel = com.eduludo.Model.ai.AiLevel.MEDIUM;
        }
        askedQuestionIds = askedQuestionIds == null ? List.of() : List.copyOf(askedQuestionIds);
        questionHelp = questionHelp == null ? QuestionHelp.NONE : questionHelp;
        players = List.copyOf(players);
        finishOrder = List.copyOf(finishOrder);
        specialSquares = List.copyOf(specialSquares);
        if (players.size() < Game.Builder.MIN_PLAYERS || players.size() > Game.Builder.MAX_PLAYERS) {
            throw new IllegalArgumentException("A saved game needs 2 to 4 players");
        }
        if (currentPlayer < 0 || currentPlayer >= players.size()) {
            throw new IllegalArgumentException("The saved current player does not exist");
        }
        if (elapsedSeconds < 0) {
            throw new IllegalArgumentException("The saved play time cannot be negative");
        }
    }

    /**
     * One seat: who plays it and where its four pieces stand ({@link Piece#IN_CASTLE} = -1).
     *
     * @param skipNextTurn a surprise made this player lose their next turn
     * @param turnsToMiss  how many turns the player still misses (Iteration 3: misses add up)
     */
    public record PlayerState(String name, PlayerColor color, boolean computer, boolean skipNextTurn,
                              List<Integer> positions, int turnsToMiss) {

        /** A seat that misses one turn when {@code skipNextTurn} is set (saves made before Iteration 3). */
        public PlayerState(String name, PlayerColor color, boolean computer, boolean skipNextTurn,
                           List<Integer> positions) {
            this(name, color, computer, skipNextTurn, positions, skipNextTurn ? 1 : 0);
        }

        public PlayerState {
            if (turnsToMiss < 0) {
                throw new IllegalArgumentException("Turns to miss cannot be negative");
            }
            if (skipNextTurn && turnsToMiss == 0) {
                turnsToMiss = 1;
            }
            skipNextTurn = turnsToMiss > 0;
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(color, "color");
            positions = List.copyOf(positions);
            if (positions.size() != Player.PIECES_PER_PLAYER) {
                throw new IllegalArgumentException("Every player has exactly " + Player.PIECES_PER_PLAYER + " pieces");
            }
        }
    }

    /**
     * A square whose type was chosen at random when the board was made.
     *
     * @param level the question level for a QUESTION square, otherwise {@code null}
     */
    public record SpecialSquare(int row, int col, SquareType type, QuestionLevel level) {

        public SpecialSquare {
            Objects.requireNonNull(type, "type");
            if (type != SquareType.SAFE && type != SquareType.QUESTION && type != SquareType.SURPRISE) {
                throw new IllegalArgumentException("Only safe, question and surprise squares are random: " + type);
            }
            if ((type == SquareType.QUESTION) != (level != null)) {
                throw new IllegalArgumentException("Exactly the question squares have a question level");
            }
        }
    }
}
