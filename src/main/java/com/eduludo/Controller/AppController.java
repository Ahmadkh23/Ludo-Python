package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.GameSnapshot;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.service.stats.PlayerStandingsReport;
import com.eduludo.service.stats.StatisticsReport;
import com.eduludo.service.stats.StatisticsService;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.Dialogs;
import com.eduludo.View.GamePanel;
import com.eduludo.View.HistoryPanel;
import com.eduludo.View.MainFrame;
import com.eduludo.View.ReportTableAdapter;
import com.eduludo.View.SetupPanel;
import com.eduludo.View.StartPanel;
import com.eduludo.View.StatisticsPanel;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Main controller: owns the window and the screens, and moves between them
 * (start, setup, game, history, statistics, question manager). It also resumes a saved game.
 */
public final class AppController implements StartPanel.Actions, SetupPanel.Actions, GameController.Exit,
        StatisticsPanel.Actions {

    private final QuestionService questions;
    private final HistoryRepository history;
    private final SavedGameRepository savedGames;
    private final StatisticsService statistics;
    private final MainFrame frame;
    private final StartPanel startPanel;
    private final SetupPanel setupPanel;
    private final GamePanel gamePanel = new GamePanel();
    private final HistoryPanel historyPanel;
    private final StatisticsPanel statisticsPanel;
    private final AdminController adminController;
    private final Random random = new SecureRandom();
    private GameController current;
    private Difficulty lastDifficulty;
    private List<Game.PlayerSpec> lastPlayers;

    public AppController(QuestionService questions, AuthService auth, HistoryRepository history,
                         SavedGameRepository savedGames) {
        this.questions = questions;
        this.history = history;
        this.savedGames = savedGames;
        this.statistics = new StatisticsService(history);
        this.frame = new MainFrame(this::exit);
        this.startPanel = new StartPanel(this);
        this.setupPanel = new SetupPanel(this);
        this.historyPanel = new HistoryPanel(this::showStart);
        this.statisticsPanel = new StatisticsPanel(this);
        AdminPanel adminPanel = new AdminPanel();
        this.adminController = new AdminController(auth, questions, adminPanel, frame, this::showStart);
        frame.addScreen(MainFrame.START, startPanel);
        frame.addScreen(MainFrame.SETUP, setupPanel);
        frame.addScreen(MainFrame.GAME, gamePanel);
        frame.addScreen(MainFrame.HISTORY, historyPanel);
        frame.addScreen(MainFrame.STATISTICS, statisticsPanel);
        frame.addScreen(MainFrame.ADMIN, adminPanel);
    }

    public void show() {
        showStart();
        frame.setVisible(true);
    }

    public void showStart() {
        Map<QuestionLevel, Integer> counts = questions.countByLevel();
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        startPanel.setBankInfo("Question bank: " + total + " questions (easy " + counts.get(QuestionLevel.EASY)
                + ", medium " + counts.get(QuestionLevel.MEDIUM) + ", hard " + counts.get(QuestionLevel.HARD) + ")");
        refreshSavedGame();
        frame.show(MainFrame.START);
    }

    /** Enables "Resume saved game" and describes the saved game, or disables it if there is none. */
    private void refreshSavedGame() {
        try {
            Optional<GameSnapshot> saved = savedGames.load();
            startPanel.setSavedGame(saved.isPresent(), saved.map(AppController::describe).orElse(""));
        } catch (RuntimeException e) {
            // A damaged file is reported when the player tries to resume it.
            startPanel.setSavedGame(savedGames.exists(), "a saved game (the file may be damaged)");
        }
    }

    private static String describe(GameSnapshot s) {
        return s.difficulty().displayName() + " game of "
                + s.players().stream().map(GameSnapshot.PlayerState::name).collect(Collectors.joining(", "))
                + ", played for " + GameRecord.formatSeconds(s.elapsedSeconds());
    }

    // ------------------------------------------------------------------ start screen

    @Override
    public void newGame() {
        frame.show(MainFrame.SETUP);
    }

    @Override
    public void resumeGame() {
        GameSnapshot snapshot;
        Game game;
        try {
            Optional<GameSnapshot> saved = savedGames.load();
            if (saved.isEmpty()) {
                Dialogs.info(frame, "Resume saved game", "There is no saved game.");
                refreshSavedGame();
                return;
            }
            snapshot = saved.get();
            game = Game.restore(snapshot, questions, random, System::currentTimeMillis);
        } catch (RuntimeException e) {
            if (Dialogs.confirm(frame, "Resume saved game", "The saved game could not be opened:\n" + e.getMessage()
                    + "\n\nDelete the saved game?")) {
                savedGames.delete();
            }
            refreshSavedGame();
            return;
        }
        // The game continues on screen now; the save is used up, so the same game cannot be resumed twice.
        savedGames.delete();
        lastDifficulty = snapshot.difficulty();
        lastPlayers = snapshot.players().stream()
                .map(p -> new Game.PlayerSpec(p.name(), p.color(), p.computer())).toList();
        play(game);
    }

    @Override
    public void statistics() {
        levelChanged(null);
        frame.show(MainFrame.STATISTICS);
    }

    @Override
    public void history() {
        try {
            historyPanel.setRecords(history.findAll());
        } catch (RuntimeException e) {
            Dialogs.error(frame, "The game history could not be read:\n" + e.getMessage());
        }
        frame.show(MainFrame.HISTORY);
    }

    @Override
    public void questionManager() {
        adminController.open();
    }

    @Override
    public void rules() {
        Dialogs.rules(frame);
    }

    @Override
    public void exit() {
        if (current != null && current.isRunning() && !current.confirmLeave("Exit")) {
            return;
        }
        if (current != null) {
            current.stop();
        }
        frame.dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------------ statistics screen

    @Override
    public void levelChanged(Difficulty level) {
        List<GameRecord> games;
        try {
            games = statistics.games();
        } catch (RuntimeException e) {
            Dialogs.error(frame, "The game history could not be read:\n" + e.getMessage());
            games = List.of();
        }
        List<ReportTableAdapter<?>> tables = new ArrayList<>();
        for (StatisticsReport<?> report : statistics.reports(level)) {
            tables.add(ReportTableAdapter.of(report, games));
        }
        statisticsPanel.show(level, statistics.overview(games, level), tables,
                new PlayerStandingsReport(level).build(games));
    }

    // ------------------------------------------------------------------ setup screen

    @Override
    public void startGame(Difficulty difficulty, List<Game.PlayerSpec> players) {
        Game game;
        try {
            Game.Builder builder = Game.builder().difficulty(difficulty).questions(questions).random(random);
            for (Game.PlayerSpec p : players) {
                builder.addPlayer(p.name(), p.color(), p.computer());
            }
            game = builder.build();
        } catch (IllegalArgumentException e) {
            Dialogs.error(frame, e.getMessage());
            return;
        }
        lastDifficulty = difficulty;
        lastPlayers = List.copyOf(players);
        play(game);
    }

    private void play(Game game) {
        current = new GameController(game, gamePanel, new ComputerPlayer(random), history, savedGames, this);
        frame.show(MainFrame.GAME);
        current.start();
    }

    @Override
    public void back() {
        showStart();
    }

    // ------------------------------------------------------------------ game screen

    @Override
    public void gameEnded(boolean playAgain) {
        current = null;
        if (playAgain) {
            setupPanel.prefill(lastDifficulty, lastPlayers);
            startGame(lastDifficulty, lastPlayers);
        } else {
            showStart();
        }
    }

    @Override
    public void gameQuit() {
        current = null;
        showStart();
    }
}
