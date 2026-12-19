package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.PlayerColor;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.View.MainFrame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.time.Clock;
import java.util.List;
import java.util.Random;

import static com.eduludo.Controller.Fakes.onEdt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The main controller with its real screens, a window without a display and dialogs that answer automatically.
 * Covers the main-menu actions, including the error paths (damaged save, unreadable history), and the client side
 * of the Memento pattern (resuming a saved game).
 */
class AppControllerTest {

    private final Fakes.Window window = new Fakes.Window();
    private final Fakes.Prompts prompts = new Fakes.Prompts();
    private final Fakes.History history = new Fakes.History();
    private final Fakes.Saves saves = new Fakes.Saves();
    private QuestionService questions;
    private AppController app;

    @BeforeEach
    void setUp() throws Exception {
        AuthService auth = new AuthService(Files.createTempDirectory("eduludo-app").resolve("admin.properties"),
                Clock.systemUTC(), 1000);
        questions = new QuestionService(new Fakes.Questions(), auth, new Random(1));
        onEdt(() -> {
            app = new AppController(questions, auth, history, saves, onClose -> {
                window.onClose = onClose;
                return window;
            }, prompts);
            app.show();
        });
    }

    @Test
    void theMainMenuOpensWithAllScreensRegistered() {
        assertTrue(window.opened, "window shown");
        assertEquals(MainFrame.START, window.shown);
        for (String screen : List.of(MainFrame.START, MainFrame.SETUP, MainFrame.GAME, MainFrame.HISTORY,
                MainFrame.STATISTICS, MainFrame.ADMIN)) {
            assertNotNull(window.screens.get(screen), "screen " + screen);
        }
        assertFalse(button(MainFrame.START, "Resume saved game").isEnabled(), "nothing to resume yet");
    }

    @Test
    void howToPlayOpensTheRules() {
        onEdt(app::rules);
        assertEquals(List.of("rules"), prompts.shown);
    }

    @Test
    void resumingWithoutASavedGameSaysSo() {
        onEdt(app::resumeGame);
        assertEquals("info: There is no saved game.", prompts.last());
        assertEquals(MainFrame.START, window.shown);
    }

    @Test
    void aDamagedSaveIsExplainedAndDeletedWhenThePlayerAgrees() {
        saves.damaged = true;
        onEdt(app::showStart);
        assertTrue(button(MainFrame.START, "Resume saved game").isEnabled(), "the damaged file can be dealt with");

        prompts.confirmAnswers.add(true);
        onEdt(app::resumeGame);

        assertTrue(prompts.last().startsWith("confirm: The saved game could not be opened"), prompts.last());
        assertTrue(prompts.last().contains("damaged"), "the reason is shown");
        assertEquals(1, saves.deletes, "deleted");
        assertFalse(button(MainFrame.START, "Resume saved game").isEnabled(), "nothing left to resume");
        assertEquals(MainFrame.START, window.shown, "the menu stays usable");
    }

    @Test
    void aDamagedSaveIsKeptWhenThePlayerSaysNo() {
        saves.damaged = true;
        prompts.confirmAnswers.add(false);
        onEdt(app::resumeGame);
        assertEquals(0, saves.deletes);
        assertTrue(saves.exists());
    }

    @Test
    void aSavedGameContinuesOnTheGameScreenAndTheSaveIsKeptWhilePlaying() {
        Game game = Game.builder().difficulty(Difficulty.MEDIUM).questions(questions).random(new Random(4))
                .addPlayer("Ahmad", PlayerColor.RED, false).addPlayer("Kasem", PlayerColor.GREEN, false).build();
        saves.save(game.createSnapshot());
        onEdt(app::showStart);
        AbstractButton resume = button(MainFrame.START, "Resume saved game");
        assertTrue(resume.isEnabled());
        assertTrue(resume.getToolTipText().contains("Ahmad, Kasem"), resume.getToolTipText());

        onEdt(app::resumeGame);

        assertEquals(MainFrame.GAME, window.shown, "the game screen is shown");
        assertEquals(0, saves.deletes, "the save is kept until the resumed game ends or is left");
        assertEquals(List.of("saves: 1"), prompts.shown, "only the list of saves (FR-11.3), no error");
        onEdt(app::gameQuit);
        assertEquals(MainFrame.START, window.shown);
    }

    @Test
    void anUnreadableHistoryIsReportedAndTheScreenStillOpens() {
        history.failure = new IllegalStateException("The history CSV header does not match the course template.");
        onEdt(app::history);
        assertTrue(prompts.last().startsWith("error: The game history could not be read"), prompts.last());
        assertEquals(MainFrame.HISTORY, window.shown);
    }

    @Test
    void skippedHistoryRowsAreReported() {
        history.skipped = 2;
        onEdt(app::history);
        assertTrue(prompts.last().contains("2 rows of the history file could not be read"), prompts.last());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("FR-12.2 Statistics skips unreadable history rows and says how many")
    void statisticsCountSkippedRows() {
        history.skipped = 1;
        onEdt(app::statistics);
        assertTrue(prompts.last().contains("1 row of the history file could not be read and is not counted"),
                prompts.last());
        assertEquals(MainFrame.STATISTICS, window.shown);
    }

    @Test
    void unreadableStatisticsAreReportedAndTheScreenStillOpens() {
        history.failure = new IllegalStateException("broken");
        onEdt(app::statistics);
        assertTrue(prompts.last().startsWith("error: The game history could not be read"), prompts.last());
        assertEquals(MainFrame.STATISTICS, window.shown);
    }

    @Test
    void invalidPlayersAreRefusedWithTheReason() {
        onEdt(() -> app.startGame(Difficulty.EASY, List.of(new Game.PlayerSpec("Dana", PlayerColor.RED, false),
                new Game.PlayerSpec("dana", PlayerColor.GREEN, false))));
        assertTrue(prompts.last().startsWith("error: "), prompts.shown.toString());
        assertEquals(MainFrame.START, window.shown, "no game started");
    }

    @Test
    void aValidSetupStartsTheGame() {
        onEdt(app::newGame);
        assertEquals(MainFrame.SETUP, window.shown);
        onEdt(() -> app.startGame(Difficulty.EASY, List.of(new Game.PlayerSpec("Omar", PlayerColor.RED, false),
                new Game.PlayerSpec("Mohamad", PlayerColor.BLUE, false))));
        assertEquals(MainFrame.GAME, window.shown);
        onEdt(app::gameQuit);
    }

    @Test
    void theStatisticsScreenOpensAndTheLevelFilterWorks() {
        onEdt(app::statistics);
        assertEquals(MainFrame.STATISTICS, window.shown);
        onEdt(() -> app.levelChanged(Difficulty.HARD));
        history.games.add(new com.eduludo.Model.GameRecord("1", java.time.LocalDateTime.of(2026, 12, 1, 9, 0),
                Difficulty.HARD, 900, List.of(new com.eduludo.Model.GameRecord.RankedPlayer(1, "Omar", PlayerColor.RED, false),
                new com.eduludo.Model.GameRecord.RankedPlayer(2, "Ahmad", PlayerColor.BLUE, false))));
        onEdt(() -> app.levelChanged(Difficulty.HARD)); // the kept tables are refreshed through the adapter
        javax.swing.JTable table = findTable(window.screens.get(MainFrame.STATISTICS));
        assertNotNull(table, "a statistics table is shown");
        assertEquals(2, table.getModel().getRowCount(), "the new game is in the refreshed table");
        assertTrue(prompts.shown.isEmpty(), prompts.shown.toString());
    }

    /**
     * Iteration 2 defect: tables drawn before the window was shown had no column headers. The History, Statistics
     * and question-manager screens attach the header themselves.
     */
    @Test
    void everyTableHasItsColumnHeaderBeforeTheWindowIsShown() {
        onEdt(app::history);
        onEdt(app::statistics); // the statistics tables are built when the screen opens
        for (String screen : List.of(MainFrame.HISTORY, MainFrame.STATISTICS, MainFrame.ADMIN)) {
            List<javax.swing.JScrollPane> scrolls = new java.util.ArrayList<>();
            collectTableScrolls(window.screens.get(screen), scrolls);
            assertFalse(scrolls.isEmpty(), screen + " has a table");
            for (javax.swing.JScrollPane scroll : scrolls) {
                assertNotNull(scroll.getColumnHeader(), screen + ": header attached");
                assertTrue(scroll.getColumnHeader().getView() instanceof javax.swing.table.JTableHeader,
                        screen + ": the column header is the table header");
            }
        }
    }

    private static void collectTableScrolls(Container root, List<javax.swing.JScrollPane> into) {
        for (Component c : root.getComponents()) {
            if (c instanceof javax.swing.JScrollPane s && s.getViewport().getView() instanceof javax.swing.JTable) {
                into.add(s);
            } else if (c instanceof Container inner) {
                collectTableScrolls(inner, into);
            }
        }
    }

    private AbstractButton button(String screen, String text) {
        AbstractButton found = find(window.screens.get(screen), text);
        assertNotNull(found, "button " + text);
        return found;
    }

    /** The first table on the screen (the player standings). */
    private static javax.swing.JTable findTable(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof javax.swing.JTable t) {
                return t;
            }
            if (c instanceof Container inner) {
                javax.swing.JTable t = findTable(inner);
                if (t != null) {
                    return t;
                }
            }
        }
        return null;
    }

    private static AbstractButton find(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && text.equals(b.getText())) {
                return b;
            }
            if (c instanceof Container inner) {
                AbstractButton b = find(inner, text);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    @Test
    void deletingAProfileNeedsAConfirmationAndKeepsTheHistory() {
        com.eduludo.View.ProfilesPanel.Actions actions = app.profileActions();
        assertNull(actions.create("Dana", com.eduludo.Model.PlayerColor.GREEN));
        assertEquals(1, app.profiles().size());
        int historyBefore = history.findAll().size();
        prompts.confirmAnswers.add(false);
        assertNull(actions.delete("dana"), "cancelled");
        assertEquals(1, app.profiles().size(), "FR-12.1: not deleted without confirmation");
        prompts.confirmAnswers.add(true);
        assertNull(actions.delete("dana"));
        assertTrue(app.profiles().isEmpty());
        assertEquals(historyBefore, history.findAll().size(), "the stored history is never changed");
        assertEquals("Choose a profile to delete.", actions.delete("nobody"));
    }
}
