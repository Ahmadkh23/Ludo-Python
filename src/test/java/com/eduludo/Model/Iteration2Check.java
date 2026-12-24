package com.eduludo.Model;

import com.eduludo.Controller.GameController;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.GamePanel;
import com.eduludo.View.ReportTableAdapter;
import com.eduludo.View.StartPanel;
import com.eduludo.View.StatisticsPanel;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.JsonSavedGameRepository;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.service.stats.PlayerStandingsReport;
import com.eduludo.service.stats.StatisticsReport;
import com.eduludo.service.stats.StatisticsService;

import javax.swing.AbstractButton;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.eduludo.Model.Iteration1Check.button;
import static com.eduludo.Model.Iteration1Check.find;
import static com.eduludo.Model.Iteration1Check.render;

/**
 * Iteration 2 interaction checks (run by verify-ui and by the build, headless): the new menu buttons,
 * resuming a saved game into the real game screen and controller, the statistics screen and the Undo/Redo
 * buttons of the question manager. Screens are saved next to the Iteration 1 screens.
 */
public class Iteration2Check {

    private static int passed;
    private static int failed;

    static void check(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("PASS " + name);
        } catch (Throwable e) {
            failed++;
            System.out.println("FAIL " + name + ": " + e);
        }
    }

    static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static GameRecord record(int day, Difficulty level, long seconds, String... ranking) {
        List<GameRecord.RankedPlayer> players = new ArrayList<>();
        for (int i = 0; i < ranking.length; i++) {
            players.add(new GameRecord.RankedPlayer(i + 1, ranking[i], null, false));
        }
        return new GameRecord("g" + day, LocalDateTime.of(2026, day <= 30 ? 11 : 12, day <= 30 ? day : day - 30, 18, 0),
                level, seconds, players);
    }

    static final List<GameRecord> SAMPLE_HISTORY = List.of(
            record(16, Difficulty.EASY, 742, "Ahmad", "Kasem", "Omar"),
            record(18, Difficulty.EASY, 655, "Omar", "Mohamad"),
            record(19, Difficulty.MEDIUM, 1530, "Kasem", "Ahmad", "Mohamad", "Omar"),
            record(21, Difficulty.MEDIUM, 1402, "Mohamad", "Kasem"),
            record(23, Difficulty.HARD, 2690, "Ahmad", "Omar", "Kasem"),
            record(25, Difficulty.EASY, 512, "Kasem", "Ahmad"),
            record(27, Difficulty.MEDIUM, 1288, "Ahmad", "Mohamad", "Kasem"),
            record(29, Difficulty.HARD, 3105, "Omar", "Ahmad", "Mohamad", "Kasem"),
            record(32, Difficulty.EASY, 598, "Mohamad", "Omar"),
            record(34, Difficulty.MEDIUM, 1377, "Ahmad", "Kasem", "Omar"));

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> check("T2.1 resume and statistics buttons on the main menu", () -> {
            List<String> calls = new ArrayList<>();
            StartPanel p = new StartPanel(new StartPanel.Actions() {
                public void newGame() { calls.add("new"); }
                public void resumeGame() { calls.add("resume"); }
                public void statistics() { calls.add("statistics"); }
                public void history() { }
                public void questionManager() { }
                public void rules() { }
                public void exit() { }
            });
            AbstractButton resume = button(p, "Resume saved game");
            require(!resume.isEnabled(), "Resume must be disabled without a saved game");
            p.setSavedGame(true, "Medium game of Ahmad, Kasem, played for 00:12:31");
            require(resume.isEnabled(), "Resume not enabled for a saved game");
            require(resume.getToolTipText().contains("Ahmad, Kasem"), "Saved game not described");
            resume.doClick();
            button(p, "Statistics").doClick();
            require(calls.equals(List.of("resume", "statistics")), "Callbacks: " + calls);
            render(p, "menu-iteration2", 1366, 768);
        }));

        SwingUtilities.invokeAndWait(() -> check("T2.1 save to disk, resume into the game screen and controller", () -> {
            try {
                Game game = Game.builder().difficulty(Difficulty.MEDIUM).random(new Random(12))
                        .questions(level -> new Question(1, level, "MVC", "Which layer holds the rules?",
                                List.of("Model", "View", "Controller", "None"), 0))
                        .addPlayer("Ahmad", PlayerColor.RED, false).addPlayer("Kasem", PlayerColor.GREEN, true)
                        .addPlayer("Mohamad", PlayerColor.YELLOW, true).addPlayer("Omar", PlayerColor.BLUE, false)
                        .build();
                ComputerPlayer ai = new ComputerPlayer(new Random(3));
                for (int i = 0; i < 90 || game.phase() != Phase.WAITING_FOR_ROLL; i++) {
                    switch (game.phase()) {
                        case WAITING_FOR_ROLL -> game.roll();
                        case CHOOSING_MOVE -> game.choose(ai.chooseMove(game));
                        case ANSWERING_QUESTION -> game.answer(0);
                        case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
                        default -> throw new IllegalStateException();
                    }
                }
                SavedGameRepository saves = new JsonSavedGameRepository(
                        Files.createTempDirectory("eduludo-save").resolve("saved-game.json"));
                saves.save(game.createSnapshot());
                Game resumed = Game.restore(saves.load().orElseThrow(),
                        level -> new Question(1, level, "MVC", "q", List.of("a", "b", "c", "d"), 0),
                        new Random(1), System::currentTimeMillis);
                GamePanel panel = new GamePanel();
                HistoryRepository noHistory = new HistoryRepository() {
                    public void save(GameRecord r) { }
                    public List<GameRecord> findAll() { return List.of(); }
                };
                GameController controller = new GameController(resumed, panel, ai, noHistory, saves,
                        new GameController.Exit() {
                            public void gameEnded(boolean again) { }
                            public void gameQuit() { }
                        });
                controller.start();
                require(resumed.createSnapshot().players().equals(game.createSnapshot().players())
                        && resumed.currentPlayer().name().equals(game.currentPlayer().name()), "Resumed game differs");
                boolean logged = find(panel, JTextPane.class).stream()
                        .anyMatch(t -> t.getText().contains("Saved game resumed"));
                require(logged, "Game log does not say the game was resumed");
                render(panel, "resumed-game", 1366, 768);
                controller.stop();
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }));

        SwingUtilities.invokeAndWait(() -> check("T2.2/T2.3 statistics screen shows every report through the adapter", () -> {
            StatisticsService service = new StatisticsService(new HistoryRepository() {
                public void save(GameRecord r) { }
                public List<GameRecord> findAll() { return SAMPLE_HISTORY; }
            });
            Difficulty[] asked = {Difficulty.HARD};
            StatisticsPanel panel = new StatisticsPanel(new StatisticsPanel.Actions() {
                public void levelChanged(Difficulty level) { asked[0] = level; }
                public void back() { }
            });
            List<ReportTableAdapter<?>> tables = new ArrayList<>();
            for (StatisticsReport<?> report : service.reports(null)) {
                tables.add(ReportTableAdapter.of(report, service.games()));
            }
            panel.show(null, service.overview(service.games(), null), tables,
                    new PlayerStandingsReport(null).build(service.games()));
            List<JTable> shown = find(panel, JTable.class);
            require(shown.size() == 3, "Expected 3 report tables, found " + shown.size());
            require(shown.get(0).getRowCount() == 4, "Player table rows: " + shown.get(0).getRowCount());
            require("Ahmad".equals(shown.get(0).getValueAt(0, 0)), "Best player is not on top");
            require(shown.get(1).getRowCount() == 3, "Level table rows");
            render(panel, "statistics", 1366, 768);
            button(panel, "Levels").doClick();
            render(panel, "statistics-levels", 1366, 768);
            @SuppressWarnings("unchecked")
            javax.swing.JComboBox<String> filter = find(panel, javax.swing.JComboBox.class).get(0);
            filter.setSelectedIndex(2);
            require(asked[0] == Difficulty.MEDIUM, "Level filter not passed to the controller");
        }));

        SwingUtilities.invokeAndWait(() -> check("T2.4 undo and redo buttons in the question manager", () -> {
            List<String> calls = new ArrayList<>();
            AdminPanel panel = new AdminPanel();
            panel.setActions(new AdminPanel.Actions() {
                public void add() { }
                public void edit(Question q) { }
                public void delete(Question q) { }
                public void undo() { calls.add("undo"); }
                public void redo() { calls.add("redo"); }
                public void changePassword() { }
                public void logout() { }
            });
            List<Question> questions = new ArrayList<>();
            String[] topics = {"MVC", "Design patterns", "Scrum", "QA", "Version control"};
            for (int i = 1; i <= 14; i++) {
                questions.add(new Question(i, QuestionLevel.values()[i % 3], topics[i % topics.length],
                        "Sample question " + i + " about " + topics[i % topics.length].toLowerCase() + "?",
                        List.of("Answer A", "Answer B", "Answer C", "Answer D"), i % 4));
            }
            panel.setQuestions(questions);
            AbstractButton undo = button(panel, "Undo");
            AbstractButton redo = button(panel, "Redo");
            require(!undo.isEnabled() && !redo.isEnabled(), "Nothing to undo at first");
            panel.setUndoRedo("delete question #12", null);
            require(undo.isEnabled() && !redo.isEnabled(), "Undo not enabled");
            require(undo.getToolTipText().contains("delete question #12"), "Undo does not say what it undoes");
            undo.doClick();
            panel.setUndoRedo(null, "delete question #12");
            redo.doClick();
            require(calls.equals(List.of("undo", "redo")), "Callbacks: " + calls);
            panel.setUndoRedo("edit question #3", null);
            render(panel, "admin-undo", 1366, 768);
        }));

        System.out.println("Iteration 2 checks: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
