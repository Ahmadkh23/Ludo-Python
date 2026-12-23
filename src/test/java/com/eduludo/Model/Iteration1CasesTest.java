package com.eduludo.Model;

import com.eduludo.Controller.GameController;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.View.GamePanel;
import com.eduludo.View.SetupPanel;
import com.eduludo.View.StartPanel;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static com.eduludo.Model.Iteration1Check.button;
import static com.eduludo.Model.Iteration1Check.find;
import static com.eduludo.Model.Iteration1Check.labelsShowing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * The executed test cases 1, 2, 3 and 7 of the Iteration 1 report as JUnit tests, on the real Swing screens and the
 * real {@link GameController}. (Cases 4, 5, 6 and 8 are in {@link GameRulesTest}, {@link ReviewRegressionTest} and
 * {@link CombinedValidationTest}; cases 9 and 10 are runs of the JAR on other computers.)
 */
class Iteration1CasesTest {

    // ------------------------------------------------------------------ case 1

    @Test
    void case1StartANewGameOnTheMenuSendsTheNewGameAction() throws Exception {
        List<String> actions = new ArrayList<>();
        onEdt(() -> {
            StartPanel menu = new StartPanel(new StartPanel.Actions() {
                public void newGame() { actions.add("new game"); }
                public void resumeGame() { actions.add("resume"); }
                public void statistics() { actions.add("statistics"); }
                public void history() { actions.add("history"); }
                public void questionManager() { actions.add("questions"); }
                public void rules() { actions.add("rules"); }
                public void exit() { actions.add("exit"); }
            });
            button(menu, "Start a new game").doClick();
        });
        assertEquals(List.of("new game"), actions);
    }

    // ------------------------------------------------------------------ cases 2 and 3

    /** The setup screen with a recorder for what it hands to the controller. */
    private static final class Setup {
        final List<List<Game.PlayerSpec>> started = new ArrayList<>();
        boolean back;
        SetupPanel panel;
        List<JTextField> names;
        @SuppressWarnings("rawtypes")
        List<JComboBox> boxes;
        AbstractButton start;

        Setup() throws Exception {
            onEdt(() -> {
                panel = new SetupPanel(new SetupPanel.Actions() {
                    public void startGame(Difficulty d, List<Game.PlayerSpec> players) { started.add(players); }
                    public void back() { back = true; }
                });
                names = find(panel, JTextField.class);
                boxes = new ArrayList<>(find(panel, JComboBox.class));
                boxes.removeIf(b -> "aiLevel".equals(b.getName()) || "questionTime".equals(b.getName())); // only players and colours
                start = button(panel, "Start game");
            });
        }
    }

    @Test
    void case2BlankNameDuplicateNameAndDuplicateColourAreRejected() throws Exception {
        Setup s = new Setup();
        onEdt(() -> {
            s.names.get(0).setText(" ");
            s.start.doClick();
        });
        assertTrue(s.started.isEmpty(), "blank name rejected");

        onEdt(() -> {
            s.names.get(0).setText("Player 2"); // the same as the second player's default name
            s.start.doClick();
        });
        assertTrue(s.started.isEmpty(), "duplicate name rejected");

        onEdt(() -> {
            s.names.get(0).setText("Alice");
            s.boxes.get(1).setSelectedItem(PlayerColor.GREEN); // the second player's colour
            s.start.doClick();
        });
        assertTrue(s.started.isEmpty(), "duplicate colour rejected");
    }

    @Test
    void case3TwoThreeAndFourPlayersAreHandedOverAndBackReturnsToTheMenu() throws Exception {
        Setup s = new Setup();
        for (int players : new int[] {2, 3, 4}) {
            onEdt(() -> {
                s.boxes.get(0).setSelectedItem(players);
                s.start.doClick();
            });
            assertEquals(players, s.started.get(s.started.size() - 1).size(), players + " players handed over");
        }
        assertEquals(3, s.started.size());
        onEdt(() -> button(s.panel, "Back").doClick());
        assertTrue(s.back, "Back goes to the menu");
    }

    // ------------------------------------------------------------------ case 7

    @Test
    void case7ThroughTheControllerRollSixSelectThePieceRollThreeAndTheTurnPasses() throws Exception {
        Game game = Game.builder()
                .board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(6, 3))
                .addPlayer("Alice", PlayerColor.RED, false)
                .addPlayer("Bob", PlayerColor.GREEN, false)
                .build();
        AtomicReference<GamePanel> panel = new AtomicReference<>();
        AtomicReference<GameController> controller = new AtomicReference<>();
        onEdt(() -> {
            panel.set(new GamePanel());
            controller.set(new GameController(game, panel.get(), new ComputerPlayer(new Random(1)), noHistory(),
                    noSaves(), noExit()));
            controller.get().start();
        });
        try {
            Piece piece = game.players().get(0).piece(1);

            onEdt(() -> button(panel.get(), "Roll dice").doClick());
            assertEquals(Phase.CHOOSING_MOVE, game.phase(), "the Roll button reached the model");

            pause(); // the controller ignores clicks for a moment after a roll
            onEdt(() -> controller.get().pieceClicked(piece));
            assertEquals(0, piece.position(), "the piece entered the start square");
            assertSame(game.players().get(0), game.currentPlayer(), "a 6 gives Alice another roll");
            onEdt(() -> assertTrue(labelsShowing(panel.get(), "Alice") >= 2, "the screen shows Alice's turn"));

            waitUntil(() -> onEdtGet(() -> button(panel.get(), "Roll dice").isEnabled()));
            onEdt(() -> button(panel.get(), "Roll dice").doClick());
            // The 3 is the only legal move, so the controller plays it for her.
            waitUntil(() -> game.currentPlayer() == game.players().get(1));
            assertEquals(3, piece.position(), "the piece moved 3");
            waitUntil(() -> onEdtGet(() -> labelsShowing(panel.get(), "Bob") >= 2));
        } finally {
            onEdt(() -> controller.get().stop());
        }
        assertFalse(controller.get().isRunning());
    }

    @Test
    void theControllerIgnoresAClickOnAnOpponentPiece() throws Exception {
        Game game = Game.builder()
                .board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(6))
                .addPlayer("Alice", PlayerColor.RED, false)
                .addPlayer("Bob", PlayerColor.GREEN, false)
                .build();
        AtomicReference<GameController> controller = new AtomicReference<>();
        onEdt(() -> {
            controller.set(new GameController(game, new GamePanel(), new ComputerPlayer(new Random(1)), noHistory(),
                    noSaves(), noExit()));
            controller.get().start();
            controller.get().roll();
        });
        try {
            pause();
            onEdt(() -> controller.get().pieceClicked(game.players().get(1).piece(1)));
            assertEquals(Phase.CHOOSING_MOVE, game.phase(), "still Alice's choice");
            assertTrue(game.players().get(1).piece(1).isInCastle(), "Bob's piece did not move");
        } finally {
            onEdt(() -> controller.get().stop());
        }
    }

    @Test
    void aComputerPlayerTakesItsTurnByItself() throws Exception {
        Game game = Game.builder()
                .board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(2))
                .addPlayer("Robot", PlayerColor.RED, true)
                .addPlayer("Bob", PlayerColor.GREEN, false)
                .build();
        AtomicReference<GameController> controller = new AtomicReference<>();
        onEdt(() -> {
            controller.set(new GameController(game, new GamePanel(), new ComputerPlayer(new Random(1)), noHistory(),
                    noSaves(), noExit()));
            controller.get().start();
        });
        try {
            // Robot rolls a 2 without any click; no piece can leave the castle, so the turn passes to Bob.
            waitUntil(() -> game.currentPlayer() == game.players().get(1));
            assertEquals(Phase.WAITING_FOR_ROLL, game.phase());
        } finally {
            onEdt(() -> controller.get().stop());
        }
    }

    // ------------------------------------------------------------------ helpers

    private static HistoryRepository noHistory() {
        return new HistoryRepository() {
            public void save(GameRecord r) { }
            public List<GameRecord> findAll() { return List.of(); }
        };
    }

    private static SavedGameRepository noSaves() {
        return new SavedGameRepository() {
            public void save(GameSnapshot snapshot) { }
            public Optional<GameSnapshot> load() { return Optional.empty(); }
            public boolean exists() { return false; }
            public void delete() { }
        };
    }

    private static GameController.Exit noExit() {
        return new GameController.Exit() {
            public void gameEnded(boolean again) { }
            public void gameQuit() { }
        };
    }

    private static void pause() throws InterruptedException {
        Thread.sleep(700);
    }

    /** Waits (up to 10 s) for the controller's timers to bring the game to the expected state. */
    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long end = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < end) {
            if (condition.getAsBoolean()) {
                Thread.sleep(700); // let the controller finish its short pause after the change
                return;
            }
            Thread.sleep(50);
        }
        fail("the controller did not reach the expected state in time");
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void onEdt(Action action) throws Exception {
        Exception[] failure = {null};
        Error[] error = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Exception e) {
                failure[0] = e;
            } catch (Error e) {
                error[0] = e;
            }
        });
        if (error[0] != null) {
            throw error[0];
        }
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    private static <T> T onEdtGet(java.util.function.Supplier<T> s) {
        AtomicReference<T> r = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> r.set(s.get()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return r.get();
    }
}
