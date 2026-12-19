package com.eduludo;

import com.eduludo.Controller.AppController;
import com.eduludo.Model.GameRecord;
import com.eduludo.persistence.DataPaths;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.JsonSavedGameRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.View.Dialogs;
import com.eduludo.View.Prompter;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens the real Swing dialogs from the real main window, the way a player does: "How to play" on the main menu,
 * resuming a damaged saved game, an unreadable history, a tampered question bank at start-up and the crash
 * message. Each dialog must really appear; it is then answered automatically. Needs a display (run by build.bat
 * without -Djava.awt.headless); without one it reports that it was skipped.
 */
public final class DialogDisplayCheck {

    private static final List<String> opened = new ArrayList<>();
    private static String answer = "OK";
    private static int failures;

    private DialogDisplayCheck() {
    }

    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("Dialog display checks skipped: no display.");
            return;
        }
        // Answers every dialog that appears: records its title and presses the chosen button.
        Timer responder = new Timer(150, e -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing()) {
                    opened.add(d.getTitle());
                    AbstractButton b = button(d.getContentPane(), answer);
                    if (b != null) {
                        b.doClick();
                    } else {
                        d.dispose();
                    }
                }
            }
        });
        responder.start();

        DataPaths paths = new DataPaths(Files.createTempDirectory("eduludo-dialogs"));
        AuthService auth = new AuthService(paths.adminCredentials(), Clock.systemUTC(), 1000);
        QuestionService questions = App.openQuestionBank(paths, auth, Prompter.SWING);
        HistoryRepository brokenHistory = new HistoryRepository() {
            @Override public void save(GameRecord record) { }
            @Override public List<GameRecord> findAll() { throw new IllegalStateException("unreadable for the check"); }
        };
        Files.writeString(paths.savedGame(), "{ damaged", StandardCharsets.UTF_8);
        JsonSavedGameRepository saves = new JsonSavedGameRepository(paths.savedGame());
        AppController[] app = new AppController[1];
        SwingUtilities.invokeAndWait(() -> app[0] = new AppController(questions, auth, brokenHistory, saves));

        check("How to play on the main menu", "How to play", "Close", () -> app[0].rules());
        byte[] damaged = Files.readAllBytes(paths.savedGame());
        check("Resume a damaged saved game (listed as \"Cannot be loaded\")", "Resume saved game", "Cancel",
                () -> app[0].resumeGame());
        require(java.util.Arrays.equals(damaged, Files.readAllBytes(paths.savedGame())),
                "the damaged save is kept unchanged (FR-11.3)");
        check("Game history that cannot be read", "EduLudo", "OK", () -> app[0].history());
        check("Statistics when the history cannot be read", "EduLudo", "OK", () -> app[0].statistics());
        com.eduludo.Model.Game game = com.eduludo.Model.Game.builder()
                .board(com.eduludo.Model.BoardFactory.createLayout(com.eduludo.Model.Difficulty.EASY))
                .addPlayer("Ann", com.eduludo.Model.PlayerColor.RED, false)
                .addPlayer("Ben", com.eduludo.Model.PlayerColor.GREEN, false)
                .build();
        boolean[] quit = {false};
        com.eduludo.Controller.GameController[] play = new com.eduludo.Controller.GameController[1];
        SwingUtilities.invokeAndWait(() -> {
            play[0] = new com.eduludo.Controller.GameController(game, new com.eduludo.View.GamePanel(),
                    new com.eduludo.Model.ai.ComputerPlayer(new java.util.Random(1)), brokenHistory, saves,
                    new com.eduludo.Controller.GameController.Exit() {
                        @Override public void gameEnded(boolean playAgain) { }
                        @Override public void gameQuit() { quit[0] = true; }
                    });
            play[0].start();
        });
        check("Pause on the game screen (SRS 3.1.1, F11)", "Game paused", "Continue", () -> play[0].pause());
        require(!quit[0] && !game.isClockPaused(), "after Continue the game goes on and its clock runs again");
        SwingUtilities.invokeAndWait(() -> play[0].stop());

        check("Crash message without a window", "EduLudo", "OK",
                () -> Dialogs.error(null, "Unexpected error (display check)"));

        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + paths.database());
             java.sql.Statement st = c.createStatement()) {
            st.executeUpdate("UPDATE questions SET text = text || ' (edited)' WHERE id = 1");
        }
        QuestionService[] restored = new QuestionService[1];
        check("Tampered question bank at start-up", "Restore question bank?", "Yes",
                () -> restored[0] = App.openQuestionBank(paths, new AuthService(paths.adminCredentials(),
                        Clock.systemUTC(), 1000), Prompter.SWING));
        require(restored[0] != null, "the original questions were restored and the game can start");

        responder.stop();
        System.out.println(failures == 0 ? "All dialog display checks passed." : failures + " dialog check(s) FAILED.");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String name, String expectedTitle, String press, Runnable action) throws Exception {
        opened.clear();
        answer = press;
        Throwable[] error = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error[0] = t;
            }
        });
        boolean ok = error[0] == null && opened.contains(expectedTitle);
        System.out.println((ok ? "PASS  " : "FAIL  ") + name + (ok ? "" : "  (dialogs seen: " + opened
                + (error[0] == null ? "" : ", error: " + error[0]) + ")"));
        if (!ok) {
            failures++;
        }
    }

    private static void require(boolean condition, String what) {
        System.out.println((condition ? "PASS  " : "FAIL  ") + what);
        if (!condition) {
            failures++;
        }
    }

    private static AbstractButton button(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && text.equals(b.getText())) {
                return b;
            }
            if (c instanceof Container inner) {
                AbstractButton b = button(inner, text);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }
}
