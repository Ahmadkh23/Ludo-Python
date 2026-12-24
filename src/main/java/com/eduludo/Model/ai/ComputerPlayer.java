package com.eduludo.Model.ai;

import com.eduludo.Model.Cell;
import com.eduludo.Model.Game;
import com.eduludo.Model.MoveOption;
import com.eduludo.Model.Piece;
import com.eduludo.Model.Player;
import com.eduludo.Model.Question;
import com.eduludo.Model.Square;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Decisions of a computer-controlled seat (SRS F7). It only reads the public game state and returns a decision; it
 * never changes the game itself (the controller performs the action). Strategy pattern: the {@link AiLevel} selects
 * how a move is chosen.
 * <ul>
 *   <li>Easy (FR-7.2): a random legal move.</li>
 *   <li>Medium (FR-7.3): the first of capture, reaching home, leaving the castle, ending on a protected square;
 *       otherwise the token closest to home.</li>
 *   <li>Hard (FR-7.4): +100 capture, +80 reaching home, +60 leaving the castle, +40 ending on a protected square,
 *       +30 forming an own Double Block, +1 per square moved, −50 ending on a non-protected square 1–6 squares
 *       ahead of an opponent token. Ties: the token closest to home, then the lowest token number.</li>
 * </ul>
 * Answers are correct with the probability of the level (FR-5.8), and the opponent token pushed back by the
 * "move an opponent" surprise is the one closest to home (FR-6.3).
 */
public final class ComputerPlayer {

    private final Random rng;
    private final AiLevel level;

    /** A medium computer player (the default level of the setup screen). */
    public ComputerPlayer(Random rng) {
        this(rng, AiLevel.MEDIUM);
    }

    public ComputerPlayer(Random rng, AiLevel level) {
        this.rng = rng;
        this.level = level;
    }

    public AiLevel level() {
        return level;
    }

    // ------------------------------------------------------------------ moves

    public MoveOption chooseMove(Game game) {
        List<MoveOption> options = game.options();
        return switch (level) {
            case EASY -> options.get(rng.nextInt(options.size()));
            case MEDIUM -> options.stream().min(Comparator.comparingInt((MoveOption o) -> priority(game, o))
                    .thenComparing(ComputerPlayer.closestToHomeFirst())).orElseThrow();
            case HARD -> options.stream().max(Comparator.comparingInt((MoveOption o) -> score(game, o))
                    .thenComparing(ComputerPlayer.closestToHomeFirst().reversed())).orElseThrow();
        };
    }

    /** Medium AI: 0 = capture, 1 = reaching home, 2 = leaving the castle, 3 = protected square, 4 = anything else. */
    static int priority(Game game, MoveOption option) {
        if (game.wouldCapture(option)) {
            return 0;
        }
        if (option.target() == game.board().finishIndex()) {
            return 1;
        }
        if (option.kind() == MoveOption.Kind.ENTER) {
            return 2;
        }
        if (targetSquare(game, option).isProtected()) {
            return 3;
        }
        return 4;
    }

    /** Hard AI: the score of FR-7.4. */
    static int score(Game game, MoveOption option) {
        Piece piece = option.piece();
        Player me = piece.owner();
        int score = 0;
        if (game.wouldCapture(option)) {
            score += 100;
        }
        if (option.target() == game.board().finishIndex()) {
            score += 80;
        }
        if (option.kind() == MoveOption.Kind.ENTER) {
            score += 60;
        }
        Square target = targetSquare(game, option);
        if (target.isProtected()) {
            score += 40;
        } else if (isAheadOfAnOpponent(game, me, target.cell())) {
            score -= 50;
        }
        long ownThere = game.piecesAt(target.cell()).stream().filter(p -> p.owner() == me && p != piece).count();
        if (ownThere >= 1 && option.target() != game.board().finishIndex()) {
            score += 30;
        }
        score += option.kind() == MoveOption.Kind.ENTER ? 0 : option.target() - piece.position();
        return score;
    }

    /** Orders options so that the token closest to home comes first, then the lowest token number. */
    private static Comparator<MoveOption> closestToHomeFirst() {
        return Comparator.comparingInt((MoveOption o) -> -o.piece().position())
                .thenComparingInt(o -> o.piece().number());
    }

    private static Square targetSquare(Game game, MoveOption option) {
        Cell cell = game.board().path(option.piece().owner().color()).get(option.target());
        return game.board().square(cell);
    }

    /** True if an opponent token is 1 to 6 squares behind the cell on that opponent's own path. */
    static boolean isAheadOfAnOpponent(Game game, Player me, Cell cell) {
        for (Player p : game.players()) {
            if (p == me) {
                continue;
            }
            int idx = game.board().path(p.color()).indexOf(cell);
            if (idx < 0) {
                continue;
            }
            for (Piece op : p.pieces()) {
                if (op.isActive() && op.position() < idx && idx - op.position() <= 6) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ questions and surprises

    /** Answers correctly with the probability of the AI level (FR-5.8); otherwise a random wrong answer. */
    public int chooseAnswer(Question question) {
        if (rng.nextDouble() < level.answerAccuracy()) {
            return question.correctIndex();
        }
        int wrong = rng.nextInt(Question.OPTION_COUNT - 1);
        return wrong >= question.correctIndex() ? wrong + 1 : wrong;
    }

    /** "Move an opponent back": pushes back the opponent token closest to home (FR-6.3). */
    public Piece chooseOpponentPiece(Game game) {
        return game.opponentCandidates().stream().max(Comparator.comparingInt(Piece::position)
                .thenComparing(Comparator.comparingInt(Piece::number).reversed())).orElseThrow();
    }
}
