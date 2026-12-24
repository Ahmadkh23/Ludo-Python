package com.eduludo.Controller;

import com.eduludo.Model.Game;
import com.eduludo.Model.GameEvent;
import com.eduludo.Model.GameListener;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.MoveOption;
import com.eduludo.Model.Phase;
import com.eduludo.Model.Piece;
import com.eduludo.Model.Player;
import com.eduludo.Model.Question;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.View.Dialogs;
import com.eduludo.View.GamePanel;

import javax.swing.Timer;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller of one game: turns user actions (Roll, click a piece, answer) into calls on the {@link Game} model,
 * plays the computer seats, and saves the result to the history when the game ends.
 * It observes the model ({@link GameListener}) to update the view. Between turns the players can save the game
 * and continue it later (Memento pattern: the game makes a {@link com.eduludo.Model.GameSnapshot}, the
 * {@link SavedGameRepository} keeps it).
 */
public final class GameController implements GameListener, GamePanel.Actions {

    /** Called when the game screen is left. */
    public interface Exit {
        /** @param playAgain true for a rematch with the same settings */
        void gameEnded(boolean playAgain);

        void gameQuit();
    }

    /** Told about every question a person answered (for the learning report). */
    public interface AnswerListener {
        void answered(Player player, Question question, boolean correct);
    }

    private static final int COMPUTER_ROLL_DELAY = 700;
    private static final int COMPUTER_MOVE_DELAY = 550;
    private static final int COMPUTER_ANSWER_DELAY = 1100;
    private static final int AFTER_ROLL_DELAY = 480;
    /** SRS FR-3.6: "No legal move" stays on the screen at least this long before the next roll is possible. */
    static final int NO_MOVE_DELAY = 1500;
    private boolean noMoveShown;
    private static final int SINGLE_OPTION_DELAY = 450;

    private final Game game;
    private final GamePanel view;
    private final ComputerPlayer computer;
    private final HistoryRepository history;
    private final SavedGameRepository savedGames;
    private final Exit exit;
    private final List<Timer> timers = new ArrayList<>();
    private boolean busy;
    private boolean stopped;
    private boolean saved;
    private AnswerListener answers = (player, question, correct) -> { };

    public GameController(Game game, GamePanel view, ComputerPlayer computer, HistoryRepository history,
                          SavedGameRepository savedGames, Exit exit) {
        this.game = game;
        this.view = view;
        this.computer = computer;
        this.history = history;
        this.savedGames = savedGames;
        this.exit = exit;
    }

    /** Sets who is told about the answers of people; computer players are never reported. */
    public GameController onAnswer(AnswerListener listener) {
        this.answers = java.util.Objects.requireNonNull(listener);
        return this;
    }

    public void start() {
        game.addListener(this);
        view.bind(game, this);
        game.start();
        next();
    }

    // ------------------------------------------------------------------ model events (Observer)

    @Override
    public void onGameEvent(Game g, GameEvent event) {
        view.log(event);
        if (event.type() == GameEvent.Type.NO_MOVES) {
            noMoveShown = true;
        }
        if (event.type() == GameEvent.Type.ROLLED) {
            view.showRoll(g.lastRoll());
        }
        view.refresh();
    }

    // ------------------------------------------------------------------ user actions

    @Override
    public void roll() {
        if (canHumanAct(Phase.WAITING_FOR_ROLL)) {
            doRoll();
        }
    }

    @Override
    public void pieceClicked(Piece piece) {
        if (canHumanAct(Phase.CHOOSING_MOVE) && piece.owner() == game.currentPlayer() && game.chooseMoveFor(piece)) {
            next();
        }
    }

    @Override
    public void quit() {
        if (confirmLeave("Quit game")) {
            stop();
            exit.gameQuit();
        }
    }

    /**
     * Asks whether to save the running game before leaving it, and saves it if asked.
     *
     * @return true if the game may be left now, false if the player cancelled or saving failed
     */
    public boolean confirmLeave(String title) {
        return whilePaused(() -> leave(title));
    }

    /**
     * SRS 3.1.1 / F11 "Pause": the clock and every pending computer step stop while the pause window is open; the
     * player continues the game or saves it and returns to the main menu.
     */
    @Override
    public void pause() {
        if (whilePaused(() -> Dialogs.paused(view, game.canSave()) && saveForLater())) {
            stop();
            exit.gameQuit();
        }
    }

    /**
     * Runs a dialog while the game stands still: the play clock pauses (SRS FR-8.4) and the timers of pending
     * computer steps are held, then restarted.
     */
    private boolean whilePaused(java.util.function.BooleanSupplier dialog) {
        game.pauseClock();
        List<Timer> held = new ArrayList<>();
        for (Timer t : timers) {
            if (t.isRunning()) {
                t.stop();
                held.add(t);
            }
        }
        try {
            return dialog.getAsBoolean();
        } finally {
            game.resumeClock();
            for (Timer t : held) {
                if (timers.contains(t)) {
                    t.restart();
                }
            }
        }
    }

    /** Saves the game for "Resume saved game"; false (after an error message) if it could not be saved. */
    private boolean saveForLater() {
        try {
            savedGames.save(game.createSnapshot());
        } catch (RuntimeException e) {
            Dialogs.error(view, e.getMessage());
            return false;
        }
        Dialogs.info(view, "Game saved", "The game was saved. Choose \"Resume saved game\" on the main menu "
                + "to continue it.");
        return true;
    }

    private boolean leave(String title) {
        switch (Dialogs.leaveGame(view, title, game.canSave())) {
            case SAVE_AND_QUIT -> {
                return saveForLater();
            }
            case QUIT_WITHOUT_SAVING -> {
                discardResumedSave();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * A resumed game keeps its save file while it is played, so a crash does not lose it. The save is used up
     * only when the resumed game ends or the player leaves it without saving again.
     */
    private void discardResumedSave() {
        if (!game.isResumed()) {
            return; // a new game must not remove an older saved game
        }
        try {
            savedGames.delete();
        } catch (RuntimeException ignored) {
            // the file stays; it can still be deleted from the main menu
        }
    }

    @Override
    public void showRules() {
        whilePaused(() -> {
            Dialogs.rules(view);
            return true;
        });
    }

    private boolean canHumanAct(Phase phase) {
        return !stopped && !busy && game.phase() == phase && !game.currentPlayer().isComputer();
    }

    // ------------------------------------------------------------------ turn flow

    private void doRoll() {
        view.setRollAllowed(false);
        busy = true;
        noMoveShown = false;
        game.roll();
        schedule(noMoveShown ? NO_MOVE_DELAY : AFTER_ROLL_DELAY, () -> {
            busy = false;
            next();
        });
    }

    /** Decides what happens next from the current phase. */
    private void next() {
        if (stopped) {
            return;
        }
        if (view.isAnimating()) {
            schedule(60, this::next); // let the pieces finish moving first
            return;
        }
        Player player = game.currentPlayer();
        boolean cpu = player.isComputer();
        view.refresh();
        switch (game.phase()) {
            case WAITING_FOR_ROLL -> {
                view.setRollAllowed(!cpu);
                if (cpu) {
                    schedule(COMPUTER_ROLL_DELAY, this::doRoll);
                }
            }
            case CHOOSING_MOVE -> {
                view.setRollAllowed(false);
                if (cpu) {
                    schedule(COMPUTER_MOVE_DELAY, () -> {
                        game.choose(computer.chooseMove(game));
                        next();
                    });
                } else if (game.options().size() == 1) {
                    // Only one legal move: play it for the player (they can still click it first).
                    MoveOption only = game.options().get(0);
                    schedule(SINGLE_OPTION_DELAY, () -> {
                        if (game.phase() == Phase.CHOOSING_MOVE && game.options().contains(only)) {
                            game.choose(only);
                            next();
                        }
                    });
                }
            }
            case ANSWERING_QUESTION -> {
                view.setRollAllowed(false);
                Question q = game.pendingQuestion();
                if (cpu) {
                    schedule(COMPUTER_ANSWER_DELAY, () -> {
                        game.answer(computer.chooseAnswer(q));
                        next();
                    });
                } else {
                    int answer = view.askQuestion(q, player);
                    if (!stopped) {
                        answers.answered(player, q, game.answer(answer));
                        next();
                    }
                }
            }
            case CHOOSING_OPPONENT -> {
                view.setRollAllowed(false);
                List<Piece> candidates = game.opponentCandidates();
                if (cpu) {
                    schedule(COMPUTER_MOVE_DELAY, () -> {
                        game.chooseOpponentPiece(computer.chooseOpponentPiece(game));
                        next();
                    });
                } else {
                    int idx = view.chooseOpponentPiece(candidates);
                    if (!stopped) {
                        game.chooseOpponentPiece(candidates.get(idx));
                        next();
                    }
                }
            }
            case GAME_OVER -> finish();
        }
    }

    private void finish() {
        if (saved) {
            return;
        }
        saved = true;
        view.setRollAllowed(false);
        GameRecord record = game.toRecord();
        HistoryOutcome outcome = saveToHistory(record);
        if (outcome != HistoryOutcome.LOST) {
            // FR-11.4: the save of a resumed game is removed only once its record is written (or kept for later);
            // if the result could not be kept anywhere, the save stays so the game is not lost (FR-9.4).
            discardResumedSave();
        }
        boolean again = view.showGameOver(record, outcome.note);
        stop();
        exit.gameEnded(again);
    }

    /** What happened to the result of a finished game (shown on the results screen, SRS FR-8.3). */
    enum HistoryOutcome {
        SAVED("Saved to the game history"),
        KEPT_FOR_LATER("Not saved yet: kept for later (history_pending.csv)"),
        LOST("NOT saved to the game history");

        final String note;

        HistoryOutcome(String note) {
            this.note = note;
        }
    }

    /** SRS FR-9.4: on a write error the player can retry or keep the result for later; it is never lost silently. */
    private HistoryOutcome saveToHistory(GameRecord record) {
        return saveToHistory(history, record, message -> Dialogs.retryHistory(view, message),
                message -> Dialogs.error(view, message));
    }

    /**
     * The decision behind {@link #saveToHistory(GameRecord)}, with the two dialogs passed in so it can be tested.
     *
     * @param retry asked with the error message; true = try again
     * @param error shows a message that the result was not kept
     */
    static HistoryOutcome saveToHistory(HistoryRepository history, GameRecord record,
                                        java.util.function.Predicate<String> retry,
                                        java.util.function.Consumer<String> error) {
        while (true) {
            try {
                history.save(record);
                return HistoryOutcome.SAVED;
            } catch (RuntimeException e) {
                if (retry.test(e.getMessage())) {
                    continue;
                }
                try {
                    if (history.keepForLater(record)) {
                        return HistoryOutcome.KEPT_FOR_LATER;
                    }
                    error.accept("The game could not be saved to the history:\n" + e.getMessage());
                } catch (RuntimeException again) {
                    error.accept("The result could not be kept for later either:\n" + again.getMessage());
                }
                return HistoryOutcome.LOST;
            }
        }
    }

    private void schedule(int delayMs, Runnable action) {
        Timer t = new Timer(delayMs, null);
        t.setRepeats(false);
        t.addActionListener(e -> {
            timers.remove(t);
            if (!stopped) {
                action.run();
            }
        });
        timers.add(t);
        t.start();
    }

    /** Stops all timers and detaches from the model and the view. */
    public void stop() {
        if (stopped) {
            return;
        }
        stopped = true;
        for (Timer t : new ArrayList<>(timers)) {
            t.stop();
        }
        timers.clear();
        game.removeListener(this);
        view.unbind();
    }

    public boolean isRunning() {
        return !stopped;
    }
}

