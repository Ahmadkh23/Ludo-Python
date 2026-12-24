package com.eduludo.Model;

import com.eduludo.Model.dice.DiceRoll;
import com.eduludo.Model.dice.DiceStrategy;
import com.eduludo.Model.dice.NormalDice;
import com.eduludo.Model.dice.UltraBoostDice;

import java.time.LocalDateTime;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

/**
 * The game engine (the "M" in MVC). Holds the complete game state and enforces every rule of the specification.
 * It has no UI code: views observe it through {@link GameListener} and controllers call its actions.
 *
 * <h2>Turn flow (State pattern, see {@link Phase})</h2>
 * <ol>
 *   <li>{@link #roll()} in WAITING_FOR_ROLL: rolls the normal die (plus the Boost/UltraBoost die on MEDIUM/HARD).</li>
 *   <li>{@link #choose(MoveOption)} in CHOOSING_MOVE: moves the chosen piece and resolves the square it lands on.</li>
 *   <li>{@link #answer(int)} in ANSWERING_QUESTION, {@link #chooseOpponentPiece(Piece)} in CHOOSING_OPPONENT.</li>
 * </ol>
 *
 * <h2>Rules implemented</h2>
 * <ul>
 *   <li>A piece leaves the castle only with a 6 on the normal die; the multiplier is then ignored.
 *       With a 6 the player may instead use the multiplied value on a piece that is already on the board.</li>
 *   <li>A 6 on the normal die gives an extra turn; the third 6 in a row is cancelled and the turn passes.</li>
 *   <li>The finish needs an exact roll; a move past it is illegal.</li>
 *   <li>Capture: landing on an unprotected square with a single opponent piece sends it back to its castle.</li>
 *   <li>Double block: two pieces of the same colour on a square stop opponents from landing on it or passing it.</li>
 *   <li>Question squares: correct answer +1/+2/+3 steps, wrong answer -1/-2/-3 by level.</li>
 *   <li>Surprise squares: see {@link Surprise}.</li>
 *   <li>The game ends when all players but one have finished; the finishing order is recorded.</li>
 * </ul>
 */
public final class Game {

    private final Board board;
    private final List<Player> players;
    private final DiceStrategy normalDie;
    private final DiceStrategy multiplierDie;
    private final DiceStrategy bonusDie;
    private final QuestionProvider questions;
    private final Random rng;
    private final LongSupplier clock;
    private final com.eduludo.Model.ai.AiLevel aiLevel;
    private final QuestionHelp help;
    /** Players who already used their 50:50 (kept in the save file). */
    private final Set<PlayerColor> fiftyFiftyUsed = new java.util.LinkedHashSet<>();
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();

    private int currentIndex;
    private Phase phase = Phase.WAITING_FOR_ROLL;
    private int consecutiveSixes;
    private boolean extraTurnOwed;
    private boolean bonusRollPending;
    private boolean bonusRollActive;
    private DiceRoll lastRoll;
    private List<MoveOption> options = List.of();
    private Question pendingQuestion;
    /** Ids of the questions asked in this game (kept in the save file, so a resumed game does not repeat them). */
    private final java.util.Set<Integer> askedQuestionIds = new java.util.LinkedHashSet<>();
    private Piece pendingPiece;
    private List<Piece> opponentCandidates = List.of();
    private Surprise lastSurprise;
    private final List<Player> finishOrder = new ArrayList<>();
    /** SRS FR-5.7: special squares each token has triggered during the current roll ("piece@row,col"). */
    private final java.util.Set<String> triggeredThisRoll = new java.util.HashSet<>();
    /** When the game was first started (wall clock), for the history entry. */
    private long startedAt;
    /** Clock reading the timer counts from; moved forward when a saved game is resumed. */
    private long timeOrigin;
    private boolean resumed;
    private long endedAt = -1;

    private Game(Builder b) {
        this.board = b.board != null ? b.board : BoardFactory.create(b.difficulty, b.rng);
        this.normalDie = b.normalDie != null ? b.normalDie : new NormalDice();
        this.multiplierDie = b.multiplierDieSet ? b.multiplierDie : board.difficulty().createMultiplierDie();
        this.bonusDie = b.bonusDie != null ? b.bonusDie : new UltraBoostDice();
        this.questions = b.questions;
        this.rng = b.rng;
        this.clock = b.clock;
        this.aiLevel = b.aiLevel;
        this.help = b.help;
        this.fiftyFiftyUsed.addAll(b.help.used());
        List<Player> list = new ArrayList<>();
        for (PlayerSpec spec : b.specs) {
            list.add(new Player(spec.name(), spec.color(), spec.computer(), board.finishIndex()));
        }
        this.players = Collections.unmodifiableList(list);
        if (b.randomFirstPlayer && !list.isEmpty()) {
            this.currentIndex = rng.nextInt(list.size()); // SRS FR-1.6: the first player is drawn at random
        }
        this.startedAt = clock.getAsLong();
        this.timeOrigin = startedAt;
    }

    // ------------------------------------------------------------------ queries

    public Board board() {
        return board;
    }

    /** Strength of the computer players of this game (SRS FR-1.5). */
    public com.eduludo.Model.ai.AiLevel aiLevel() {
        return aiLevel;
    }

    public Difficulty difficulty() {
        return board.difficulty();
    }

    public List<Player> players() {
        return players;
    }

    public Player currentPlayer() {
        return players.get(currentIndex);
    }

    public Phase phase() {
        return phase;
    }

    public DiceRoll lastRoll() {
        return lastRoll;
    }

    /** True while the current roll is the surprise bonus roll (UltraBoost). */
    public boolean isBonusRollActive() {
        return bonusRollActive;
    }

    /** Legal moves for the current roll (only meaningful in CHOOSING_MOVE). */
    public List<MoveOption> options() {
        return options;
    }

    public Question pendingQuestion() {
        return pendingQuestion;
    }

    /** Ids of the questions this game has asked so far (in order; kept in the save file). */
    public List<Integer> askedQuestionIds() {
        return List.copyOf(askedQuestionIds);
    }

    public Piece pendingPiece() {
        return pendingPiece;
    }

    /** Opponent pieces that may be pushed back by the "move opponent" surprise. */
    public List<Piece> opponentCandidates() {
        return opponentCandidates;
    }

    public Surprise lastSurprise() {
        return lastSurprise;
    }

    public List<Player> finishOrder() {
        return Collections.unmodifiableList(finishOrder);
    }

    public int consecutiveSixes() {
        return consecutiveSixes;
    }

    /** The multiplier die used on this level, or null on EASY. */
    public DiceStrategy multiplierDie() {
        return multiplierDie;
    }

    public long elapsedSeconds() {
        long end = endedAt >= 0 ? endedAt : pausedAt >= 0 ? pausedAt : clock.getAsLong();
        return Math.max(0, (end - timeOrigin) / 1000);
    }

    /** When the clock was paused, or -1 while it runs. */
    private long pausedAt = -1;

    /**
     * Stops the play-time clock, for example while the Quit or Rules dialog is open (SRS FR-8.4: only active play
     * time counts). Does nothing if it is already paused or the game is over.
     */
    public void pauseClock() {
        if (pausedAt < 0 && endedAt < 0) {
            pausedAt = clock.getAsLong();
        }
    }

    /** Starts the play-time clock again; the paused time is not counted. */
    public void resumeClock() {
        if (pausedAt >= 0) {
            timeOrigin += clock.getAsLong() - pausedAt;
            pausedAt = -1;
        }
    }

    public boolean isClockPaused() {
        return pausedAt >= 0;
    }

    public boolean isOver() {
        return phase == Phase.GAME_OVER;
    }

    /** The cell a piece stands on, or null while it is in its castle. */
    public Cell cellOf(Piece piece) {
        return piece.isInCastle() ? null : board.path(piece.owner().color()).get(piece.position());
    }

    public Square squareOf(Piece piece) {
        Cell c = cellOf(piece);
        return c == null ? null : board.square(c);
    }

    /** All pieces (of every player) currently standing on the cell. */
    public List<Piece> piecesAt(Cell cell) {
        List<Piece> result = new ArrayList<>();
        for (Player p : players) {
            for (Piece piece : p.pieces()) {
                if (!piece.isInCastle() && cell.equals(cellOf(piece))) {
                    result.add(piece);
                }
            }
        }
        return result;
    }

    /** True if some player other than {@code mover} has two or more pieces on the cell (a Double Block). */
    public boolean isBlockedFor(Cell cell, Player mover) {
        for (Player p : players) {
            if (p == mover) {
                continue;
            }
            int count = 0;
            for (Piece piece : p.pieces()) {
                if (!piece.isInCastle() && cell.equals(cellOf(piece))) {
                    count++;
                }
            }
            if (count >= 2) {
                return true;
            }
        }
        return false;
    }

    /** True if the move would capture at least one opponent piece (used by the computer player and the UI). */
    public boolean wouldCapture(MoveOption option) {
        Player mover = option.piece().owner();
        Cell target = board.path(mover.color()).get(option.target());
        Square sq = board.square(target);
        if (sq.isProtected()) {
            return false;
        }
        for (Player p : players) {
            if (p != mover && countAt(p, target) == 1) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ listeners

    public void addListener(GameListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    public void removeListener(GameListener listener) {
        listeners.remove(listener);
    }

    private void fire(GameEvent.Type type, String message) {
        GameEvent event = new GameEvent(type, message);
        for (GameListener l : listeners) {
            l.onGameEvent(this, event);
        }
    }

    /** Announces the first player. Call once after listeners are attached. */
    public void start() {
        if (resumed) {
            fire(GameEvent.Type.GAME_STARTED, "Saved game resumed on " + difficulty().displayName() + " level. It's "
                    + currentPlayer().name() + "'s turn (" + currentPlayer().color().displayName() + ").");
            return;
        }
        fire(GameEvent.Type.GAME_STARTED, "Game started on " + difficulty().displayName() + " level. "
                + currentPlayer().name() + " (" + currentPlayer().color().displayName() + ") rolls first.");
    }

    /** True if this game was rebuilt from a saved {@link GameSnapshot}. */
    public boolean isResumed() {
        return resumed;
    }

    // ------------------------------------------------------------------ save and resume (Memento pattern)

    /** A game can be saved between turns, when the current player has not rolled yet. */
    public boolean canSave() {
        return phase == Phase.WAITING_FOR_ROLL;
    }

    /**
     * Memento pattern, originator side: captures the complete state needed to continue this game later.
     *
     * @throws IllegalStateException if the game is in the middle of a turn or already over
     */
    public GameSnapshot createSnapshot() {
        if (!canSave()) {
            throw new IllegalStateException("A game can only be saved between turns, before the dice are rolled");
        }
        List<GameSnapshot.PlayerState> seats = new ArrayList<>();
        for (Player p : players) {
            List<Integer> positions = new ArrayList<>();
            for (Piece piece : p.pieces()) {
                positions.add(piece.position());
            }
            seats.add(new GameSnapshot.PlayerState(p.name(), p.color(), p.isComputer(), p.isSkipNextTurn(), positions,
                    p.turnsToMiss()));
        }
        List<GameSnapshot.SpecialSquare> special = new ArrayList<>();
        for (Square s : board.squares()) {
            if (s.type() == SquareType.SAFE || s.type() == SquareType.QUESTION || s.type() == SquareType.SURPRISE) {
                special.add(new GameSnapshot.SpecialSquare(s.cell().row(), s.cell().col(), s.type(), s.questionLevel()));
            }
        }
        return new GameSnapshot(GameSnapshot.CURRENT_VERSION, difficulty(), startedAt, elapsedSeconds(), currentIndex,
                consecutiveSixes, extraTurnOwed, bonusRollPending, bonusRollActive, seats,
                finishOrder.stream().map(Player::color).toList(), special, aiLevel, List.copyOf(askedQuestionIds),
                new QuestionHelp(help.seconds(), help.fiftyFifty(), List.copyOf(fiftyFiftyUsed)));
    }

    /**
     * Memento pattern, originator side: builds a game that continues exactly where the snapshot was taken -
     * same board, same pieces, same player to roll, and the timer going on from the saved play time.
     *
     * @throws IllegalArgumentException if the snapshot does not describe a valid game
     */
    public static Game restore(GameSnapshot snapshot, QuestionProvider questions, Random rng, LongSupplier clock) {
        if (snapshot.version() != GameSnapshot.CURRENT_VERSION) {
            throw new IllegalArgumentException("Unsupported save file version " + snapshot.version());
        }
        Builder builder = builder()
                .board(BoardFactory.restore(snapshot.difficulty(), snapshot.specialSquares()))
                .questions(questions)
                .random(rng)
                .aiLevel(snapshot.aiLevel())
                .questionHelp(snapshot.questionHelp())
                .clock(clock);
        for (GameSnapshot.PlayerState seat : snapshot.players()) {
            builder.addPlayer(seat.name(), seat.color(), seat.computer());
        }
        Game game = builder.build();
        for (int i = 0; i < snapshot.players().size(); i++) {
            GameSnapshot.PlayerState seat = snapshot.players().get(i);
            Player player = game.players.get(i);
            if (player.color() != seat.color()) {
                throw new IllegalArgumentException("The saved players are not in seating order");
            }
            player.setTurnsToMiss(seat.turnsToMiss());
            for (int n = 0; n < Player.PIECES_PER_PLAYER; n++) {
                player.pieces().get(n).setPosition(seat.positions().get(n));
            }
        }
        for (PlayerColor color : snapshot.finishOrder()) {
            Player finished = game.players.stream().filter(p -> p.color() == color).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown player in the finishing order: " + color));
            if (!finished.hasFinished() || game.finishOrder.contains(finished)) {
                throw new IllegalArgumentException("The saved finishing order does not match the pieces");
            }
            game.finishOrder.add(finished);
        }
        long finished = game.players.stream().filter(Player::hasFinished).count();
        if (finished != game.finishOrder.size()) {
            throw new IllegalArgumentException("A player who has finished is missing from the saved finishing order");
        }
        if (game.players.size() - finished < 2) {
            throw new IllegalArgumentException("The saved game is already over");
        }
        game.requireNoSharedUnprotectedSquares();
        if (snapshot.consecutiveSixes() < 0 || snapshot.consecutiveSixes() > 2) {
            throw new IllegalArgumentException("Invalid number of sixes in a row: " + snapshot.consecutiveSixes()
                    + " (the third six ends the turn, so it is 0 to 2)");
        }
        game.currentIndex = snapshot.currentPlayer();
        if (game.currentPlayer().hasFinished()) {
            throw new IllegalArgumentException("The saved current player has already finished");
        }
        game.consecutiveSixes = snapshot.consecutiveSixes();
        game.extraTurnOwed = snapshot.extraTurnOwed();
        game.bonusRollPending = snapshot.bonusRollPending();
        game.bonusRollActive = snapshot.bonusRollActive();
        game.startedAt = snapshot.startedAtMillis();
        game.timeOrigin = clock.getAsLong() - snapshot.elapsedSeconds() * 1000;
        game.askedQuestionIds.addAll(snapshot.askedQuestionIds());
        game.phase = Phase.WAITING_FOR_ROLL;
        game.resumed = true;
        return game;
    }

    /**
     * In a real game pieces of two players never stand on the same unprotected square (the second one captures the
     * first, and a Double Block cannot be landed on). A save file that breaks this was edited by hand.
     */
    private void requireNoSharedUnprotectedSquares() {
        for (Player p : players) {
            for (Piece piece : p.pieces()) {
                Square square = squareOf(piece);
                if (square == null || square.isProtected()) {
                    continue;
                }
                for (Player other : players) {
                    if (other != p && countAt(other, square.cell()) > 0) {
                        throw new IllegalArgumentException("Pieces of " + p.name() + " and " + other.name()
                                + " stand on the same unprotected square");
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ actions

    /** Rolls the dice for the current player. */
    public DiceRoll roll() {
        requirePhase(Phase.WAITING_FOR_ROLL);
        triggeredThisRoll.clear();
        Player player = currentPlayer();
        boolean bonus = bonusRollActive;
        int normal = normalDie.roll(rng);
        DiceStrategy multDie = bonus ? bonusDie : multiplierDie;
        int face = multDie == null ? 0 : multDie.roll(rng);
        int steps = multDie == null ? normal : normal * (face - 1);
        lastRoll = new DiceRoll(normal, face, multDie == null ? null : multDie.name(), steps, bonus);
        fire(GameEvent.Type.ROLLED, player.name() + (bonus ? " (bonus roll)" : "") + " rolled " + lastRoll.describe() + ".");

        if (bonus && normal == 6) extraTurnOwed = true;
        if (!bonus) {
            if (normal == 6) {
                consecutiveSixes++;
                if (consecutiveSixes == 3) {
                    fire(GameEvent.Type.THIRD_SIX, "Third 6 in a row! The roll is cancelled and the turn passes.");
                    nextPlayer();
                    return lastRoll;
                }
                extraTurnOwed = true;
            } else {
                consecutiveSixes = 0;
                extraTurnOwed = false;
            }
        }

        options = computeOptions(player, lastRoll);
        if (options.isEmpty()) {
            fire(GameEvent.Type.NO_MOVES, player.name() + " has no legal move.");
            finishAction();
        } else {
            phase = Phase.CHOOSING_MOVE;
        }
        return lastRoll;
    }

    /** Performs one of {@link #options()}. */
    public void choose(MoveOption option) {
        requirePhase(Phase.CHOOSING_MOVE);
        if (!options.contains(option)) {
            throw new IllegalArgumentException("Not a legal move: " + option);
        }
        options = List.of();
        Piece piece = option.piece();
        if (option.kind() == MoveOption.Kind.ENTER) {
            piece.setPosition(0);
            fire(GameEvent.Type.ENTERED, piece + " enters the board.");
            land(piece, false);
        } else {
            int moved = option.target() - piece.position();
            piece.setPosition(option.target());
            fire(GameEvent.Type.MOVED, piece + " moves " + moved + " squares.");
            land(piece, true);
        }
    }

    /** Convenience for the UI: performs the legal move of this piece, if there is one. */
    public boolean chooseMoveFor(Piece piece) {
        for (MoveOption o : options) {
            if (o.piece() == piece) {
                choose(o);
                return true;
            }
        }
        return false;
    }

    /**
     * How many squares the questioned piece would really move for a right or wrong answer (SRS FR-5.3: the dialog
     * shows the resulting move). Less than the question's value in front of a block, at the start square or near
     * the finish. Changes nothing.
     */
    public int squaresForAnswer(boolean correct) {
        requirePhase(Phase.ANSWERING_QUESTION);
        Piece piece = pendingPiece;
        int before = piece.position();
        int k = pendingQuestion.level().steps();
        int moved = correct ? advanceFreely(piece, k) : moveBack(piece, k);
        piece.setPosition(before);
        return moved;
    }

    /** Seconds a player has for a question, 0 = no limit. */
    public int questionSeconds() {
        return help.seconds();
    }

    /** True if the current player may still remove two wrong answers from the open question. */
    public boolean canUseFiftyFifty() {
        return help.fiftyFifty() && phase == Phase.ANSWERING_QUESTION && !currentPlayer().isComputer()
                && !fiftyFiftyUsed.contains(currentPlayer().color());
    }

    /**
     * Uses the current player's only 50:50 of this game on the open question.
     *
     * @return the indexes of the two wrong answers to remove, in ascending order
     */
    public List<Integer> useFiftyFifty() {
        if (!canUseFiftyFifty()) {
            throw new IllegalStateException("The 50:50 cannot be used now");
        }
        List<Integer> wrong = new ArrayList<>();
        for (int i = 0; i < Question.OPTION_COUNT; i++) {
            if (!pendingQuestion.isCorrect(i)) {
                wrong.add(i);
            }
        }
        wrong.remove(rng.nextInt(wrong.size()));
        fiftyFiftyUsed.add(currentPlayer().color());
        fire(GameEvent.Type.HELP_USED, currentPlayer().name() + " used the 50:50: two wrong answers are gone.");
        return List.copyOf(wrong);
    }

    /** Answers the pending question with answer index 0 to 3. Returns true if correct. */
    public boolean answer(int answerIndex) {
        requirePhase(Phase.ANSWERING_QUESTION);
        if (answerIndex < 0 || answerIndex >= Question.OPTION_COUNT) {
            throw new IllegalArgumentException("Answer must be between 0 and 3");
        }
        Question q = pendingQuestion;
        Piece piece = pendingPiece;
        pendingQuestion = null;
        pendingPiece = null;
        boolean correct = q.isCorrect(answerIndex);
        int k = q.level().steps();
        int moved = correct ? advanceFreely(piece, k) : moveBack(piece, k);
        fire(GameEvent.Type.QUESTION_ANSWERED, correct
                ? "Correct! " + piece + " moves " + moved + " forward."
                : "Wrong (the answer was: " + q.options().get(q.correctIndex()) + "). " + piece + " moves " + moved + " back.");
        if (moved > 0) land(piece, true);
        else finishAction();
        return correct;
    }

    /** Surprise "move an opponent": rolls the normal die and moves the chosen opponent piece back half of it. */
    public int chooseOpponentPiece(Piece target) {
        requirePhase(Phase.CHOOSING_OPPONENT);
        if (!opponentCandidates.contains(target)) {
            throw new IllegalArgumentException("Not a valid opponent piece: " + target);
        }
        opponentCandidates = List.of();
        int roll = normalDie.roll(rng);
        int half = (roll + 1) / 2;
        int moved = moveBack(target, half);
        fire(GameEvent.Type.OPPONENT_MOVED, "Rolled " + roll + ": " + target + " moves back " + moved + " (half of " + roll + ").");
        // The pushed piece can still capture, but its new square's question/surprise is not triggered:
        // it is not its owner's turn, so the current player must not answer for it or win its bonus roll.
        if (moved > 0) land(target, false);
        else finishAction();
        return moved;
    }

    // ------------------------------------------------------------------ rules

    private List<MoveOption> computeOptions(Player player, DiceRoll roll) {
        List<MoveOption> result = new ArrayList<>();
        List<MoveOption> partialMoves = new ArrayList<>();
        List<Cell> path = board.path(player.color());
        int finish = board.finishIndex();
        for (Piece piece : player.pieces()) {
            if (piece.isFinished()) {
                continue;
            }
            if (piece.isInCastle()) {
                // Leaving the castle uses the normal die only.
                if (roll.normal() == 6 && !isBlockedFor(path.get(0), player)) {
                    result.add(new MoveOption(piece, MoveOption.Kind.ENTER, 0));
                }
            } else {
                int steps = squareOf(piece).type() == SquareType.HOME ? roll.normal() : roll.steps();
                if (steps <= 0) continue;
                int target = piece.position() + steps;
                if (target <= finish) {
                    int reachable = piece.position();
                    while (reachable < target && !isBlockedFor(path.get(reachable + 1), player)) {
                        reachable++;
                    }
                    if (reachable == target) {
                        result.add(new MoveOption(piece, MoveOption.Kind.MOVE, target));
                    } else if (reachable > piece.position()) {
                        partialMoves.add(new MoveOption(piece, MoveOption.Kind.MOVE, reachable));
                    }
                }
            }
        }
        // SRS FR-4.4: a token whose way is blocked stops on the square directly before the block, whatever the
        // remaining steps, so that move is offered next to the full moves of the other tokens.
        result.addAll(partialMoves);
        return List.copyOf(result);
    }

    private void land(Piece piece, boolean squareEffects) {
        while (true) {
            if (piece.isInCastle()) { finishAction(); return; }
            Square square = squareOf(piece);
            if (!square.isProtected()) captureAt(piece, square.cell());
            if (piece.isFinished()) { onPieceFinished(piece); finishAction(); return; }
            boolean special = square.type() == SquareType.QUESTION || square.type() == SquareType.SURPRISE;
            if (squareEffects && special && !triggeredThisRoll.add(piece + "@" + square.cell().row() + ","
                    + square.cell().col())) {
                // FR-5.7: the same token triggers the same special square at most once per roll (no endless chains).
                fire(GameEvent.Type.MOVED, piece + " is back on a square it already used this roll: no effect.");
                finishAction();
                return;
            }
            if (squareEffects && square.type() == SquareType.QUESTION) {
                if (questions == null) throw new IllegalStateException("No question provider configured");
                pendingQuestion = questions.draw(square.questionLevel(), askedQuestionIds);
                pendingPiece = piece;
                phase = Phase.ANSWERING_QUESTION;
                fire(GameEvent.Type.QUESTION_ASKED, piece + " landed on a "
                        + square.questionLevel().displayName().toLowerCase(Locale.ROOT) + " question square.");
                return;
            }
            if (squareEffects && square.type() == SquareType.SURPRISE) {
                lastSurprise = Surprise.draw(rng);
                fire(GameEvent.Type.SURPRISE, "Surprise for " + piece + ": " + lastSurprise.description());
                int before = piece.position();
                if (lastSurprise.apply(this, piece)) return;
                if (piece.position() != before) continue;
            }
            finishAction();
            return;
        }
    }

    private void captureAt(Piece mover, Cell cell) {
        for (Player p : players) {
            if (p == mover.owner()) {
                continue;
            }
            if (countAt(p, cell) == 1) {
                for (Piece victim : p.pieces()) {
                    if (!victim.isInCastle() && cell.equals(cellOf(victim))) {
                        victim.setPosition(Piece.IN_CASTLE);
                        fire(GameEvent.Type.CAPTURED, mover + " captured " + victim + "! It goes back to its castle.");
                    }
                }
            }
        }
    }

    private int countAt(Player p, Cell cell) {
        int count = 0;
        for (Piece piece : p.pieces()) {
            if (!piece.isInCastle() && cell.equals(cellOf(piece))) {
                count++;
            }
        }
        return count;
    }

    /** Moves forward up to k squares, stopping before an opponent block or at the finish. Returns squares moved. */
    private int advanceFreely(Piece piece, int k) {
        if (piece.isInCastle() || piece.isFinished()) {
            return 0;
        }
        List<Cell> path = board.path(piece.owner().color());
        int moved = 0;
        while (moved < k && piece.position() < board.finishIndex()
                && !isBlockedFor(path.get(piece.position() + 1), piece.owner())) {
            piece.setPosition(piece.position() + 1);
            moved++;
        }
        return moved;
    }

    /** Moves back up to k squares, never behind the START square and never onto an opponent block. */
    private int moveBack(Piece piece, int k) {
        if (piece.isInCastle() || piece.isFinished()) {
            return 0;
        }
        List<Cell> path = board.path(piece.owner().color());
        int moved = 0;
        while (moved < k && piece.position() > 0 && !isBlockedFor(path.get(piece.position() - 1), piece.owner())) {
            piece.setPosition(piece.position() - 1);
            moved++;
        }
        return moved;
    }

    private void onPieceFinished(Piece piece) {
        fire(GameEvent.Type.PIECE_FINISHED, piece + " reached the finish!");
        Player owner = piece.owner();
        if (owner.hasFinished() && !finishOrder.contains(owner)) {
            finishOrder.add(owner);
            fire(GameEvent.Type.PLAYER_FINISHED, owner.name() + " finished in place " + finishOrder.size() + "!");
        }
    }

    /** Ends the current action: game over, bonus roll, extra turn for a 6, or the next player. */
    private void finishAction() {
        options = List.of();
        if (checkGameOver()) {
            return;
        }
        Player player = currentPlayer();
        if (player.hasFinished()) {
            nextPlayer();
            return;
        }
        if (bonusRollPending) {
            bonusRollPending = false;
            bonusRollActive = true;
            phase = Phase.WAITING_FOR_ROLL;
            fire(GameEvent.Type.BONUS_ROLL, player.name() + " gets a bonus roll with the UltraBoost die.");
            return;
        }
        bonusRollActive = false;
        if (extraTurnOwed) {
            extraTurnOwed = false;
            phase = Phase.WAITING_FOR_ROLL;
            fire(GameEvent.Type.EXTRA_TURN, player.name() + " rolled a 6 and rolls again.");
            return;
        }
        nextPlayer();
    }

    private boolean checkGameOver() {
        long remaining = players.stream().filter(p -> !p.hasFinished()).count();
        if (remaining > 1) {
            return false;
        }
        for (Player p : players) {
            if (!finishOrder.contains(p)) {
                finishOrder.add(p);
            }
        }
        phase = Phase.GAME_OVER;
        endedAt = clock.getAsLong();
        fire(GameEvent.Type.GAME_OVER, "Game over! Winner: " + finishOrder.get(0).name() + ".");
        return true;
    }

    private void nextPlayer() {
        consecutiveSixes = 0;
        extraTurnOwed = false;
        bonusRollPending = false;
        bonusRollActive = false;
        options = List.of();
        int n = players.size();
        int idx = currentIndex;
        int bound = n * (2 + players.stream().mapToInt(Player::turnsToMiss).sum());
        for (int i = 0; i < bound; i++) {
            idx = (idx + 1) % n;
            Player candidate = players.get(idx);
            if (candidate.hasFinished()) {
                continue;
            }
            if (candidate.isSkipNextTurn()) {
                candidate.missTurn();
                fire(GameEvent.Type.TURN_SKIPPED, candidate.name() + " loses this turn"
                        + (candidate.isSkipNextTurn() ? " (" + candidate.turnsToMiss() + " more to miss)." : "."));
                continue;
            }
            currentIndex = idx;
            phase = Phase.WAITING_FOR_ROLL;
            fire(GameEvent.Type.TURN_CHANGED, "It's " + candidate.name() + "'s turn (" + candidate.color().displayName() + ").");
            return;
        }
        throw new IllegalStateException("No player can take a turn");
    }

    private void requirePhase(Phase expected) {
        if (phase != expected) {
            throw new IllegalStateException("Action not allowed in phase " + phase + " (expected " + expected + ")");
        }
    }

    // ------------------------------------------------------------------ surprise hooks (called by Surprise)

    void surpriseSendToFinish(Piece piece) {
        piece.setPosition(board.finishIndex());
    }

    void surpriseSendToCastle(Piece piece) {
        piece.setPosition(Piece.IN_CASTLE);
    }

    void surpriseMoveBack(Piece piece, int squares) {
        moveBack(piece, squares);
    }

    void surpriseLoseNextTurn(Player player) {
        player.addTurnToMiss();
    }

    void surpriseGrantBonusRoll() {
        bonusRollPending = true;
    }

    /** Returns true if the player must now choose an opponent piece. */
    boolean surpriseRequestOpponent(Piece piece) {
        List<Piece> candidates = new ArrayList<>();
        for (Player p : players) {
            if (p != piece.owner()) {
                for (Piece op : p.pieces()) {
                    // SRS FR-6.3: only a token on the shared track, not in its home lane or at home
                    if (op.isActive() && op.position() > 0 && squareOf(op).type() != SquareType.HOME) {
                        candidates.add(op);
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            fire(GameEvent.Type.OPPONENT_MOVED, "No opponent piece can be moved back. Nothing happens.");
            return false;
        }
        opponentCandidates = List.copyOf(candidates);
        phase = Phase.CHOOSING_OPPONENT;
        return true;
    }

    // ------------------------------------------------------------------ history

    /** Builds the history entry for a finished game. */
    public GameRecord toRecord() {
        if (!isOver()) {
            throw new IllegalStateException("The game is not over yet");
        }
        List<GameRecord.RankedPlayer> ranking = new ArrayList<>();
        for (int i = 0; i < finishOrder.size(); i++) {
            Player p = finishOrder.get(i);
            ranking.add(new GameRecord.RankedPlayer(i + 1, p.name(), p.color(), p.isComputer()));
        }
        return new GameRecord(UUID.randomUUID().toString().substring(0, 8), Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDateTime(), difficulty(),
                elapsedSeconds(), ranking);
    }

    // ------------------------------------------------------------------ builder

    /** A seat at the table before the game starts. */
    public record PlayerSpec(String name, PlayerColor color, boolean computer) {
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Builder pattern: validates the setup (2-4 players, unique colours and names) and creates the game. */
    public static final class Builder {
        public static final int MIN_PLAYERS = 2;
        public static final int MAX_PLAYERS = 4;
        public static final int MAX_NAME_LENGTH = 20;

        private Difficulty difficulty = Difficulty.EASY;
        private final List<PlayerSpec> specs = new ArrayList<>();
        private QuestionProvider questions;
        private Random rng = new Random();
        private LongSupplier clock = System::currentTimeMillis;
        private Board board;
        private DiceStrategy normalDie;
        private DiceStrategy multiplierDie;
        private boolean multiplierDieSet;
        private com.eduludo.Model.ai.AiLevel aiLevel = com.eduludo.Model.ai.AiLevel.MEDIUM;
        private QuestionHelp help = QuestionHelp.NONE;
        private boolean randomFirstPlayer;
        private DiceStrategy bonusDie;

        public Builder difficulty(Difficulty difficulty) {
            this.difficulty = Objects.requireNonNull(difficulty);
            return this;
        }

        /** Draws the first player at random (SRS FR-1.6); without it the first seat starts, as in the tests. */
        public Builder randomFirstPlayer() {
            this.randomFirstPlayer = true;
            return this;
        }

        /** Strength of the computer players; Medium when not set. */
        public Builder aiLevel(com.eduludo.Model.ai.AiLevel aiLevel) {
            this.aiLevel = Objects.requireNonNull(aiLevel);
            return this;
        }

        /** Time limit and 50:50 for the questions; none when not set. */
        public Builder questionHelp(QuestionHelp help) {
            this.help = Objects.requireNonNull(help);
            return this;
        }

        public Builder addPlayer(String name, PlayerColor color, boolean computer) {
            specs.add(new PlayerSpec(name == null ? "" : name.strip(), color, computer));
            return this;
        }

        public Builder questions(QuestionProvider questions) {
            this.questions = questions;
            return this;
        }

        public Builder random(Random rng) {
            this.rng = Objects.requireNonNull(rng);
            return this;
        }

        public Builder clock(LongSupplier clock) {
            this.clock = Objects.requireNonNull(clock);
            return this;
        }

        /** Use a prepared board (tests). Its difficulty overrides {@link #difficulty}. */
        public Builder board(Board board) {
            this.board = board;
            return this;
        }

        public Builder normalDie(DiceStrategy die) {
            this.normalDie = die;
            return this;
        }

        public Builder multiplierDie(DiceStrategy die) {
            this.multiplierDie = die;
            this.multiplierDieSet = true;
            return this;
        }

        public Builder bonusDie(DiceStrategy die) {
            this.bonusDie = die;
            return this;
        }

        public Game build() {
            if (specs.size() < MIN_PLAYERS || specs.size() > MAX_PLAYERS) {
                throw new IllegalArgumentException("A game needs 2 to 4 players");
            }
            Set<PlayerColor> colors = new HashSet<>();
            Set<String> names = new HashSet<>();
            for (PlayerSpec s : specs) {
                if (s.color() == null) {
                    throw new IllegalArgumentException("Every player needs a colour");
                }
                if (!colors.add(s.color())) {
                    throw new IllegalArgumentException("Each player must have a different colour");
                }
                if (s.name().isEmpty()) {
                    throw new IllegalArgumentException("Every player needs a name");
                }
                if (s.name().length() > MAX_NAME_LENGTH) {
                    throw new IllegalArgumentException("Names can have at most " + MAX_NAME_LENGTH + " characters");
                }
                if (s.name().indexOf(',') >= 0 || s.name().indexOf('"') >= 0
                        || s.name().indexOf('\n') >= 0 || s.name().indexOf('\r') >= 0) {
                    throw new IllegalArgumentException("Names cannot contain commas, quotation marks or line breaks");
                }
                if (!names.add(s.name().toLowerCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("Each player must have a different name");
                }
            }
            Difficulty level = board != null ? board.difficulty() : difficulty;
            if (level != Difficulty.EASY && questions == null) {
                throw new IllegalArgumentException("Medium and Hard games need a question bank");
            }
            // Turn order follows the clockwise seating order of the colours.
            specs.sort((a, b) -> Integer.compare(a.color().ordinal(), b.color().ordinal()));
            return new Game(this);
        }
    }
}
