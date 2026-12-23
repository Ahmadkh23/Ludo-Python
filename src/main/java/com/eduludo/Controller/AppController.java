package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.GameSnapshot;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.ai.AiLevel;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.SaveSlots;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.service.stats.PlayerStandingsReport;
import com.eduludo.service.stats.StatisticsReport;
import com.eduludo.service.stats.StatisticsService;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.AppWindow;
import com.eduludo.View.GamePanel;
import com.eduludo.View.HistoryPanel;
import com.eduludo.View.MainFrame;
import com.eduludo.View.Prompter;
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
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Main controller: owns the window and the screens, and moves between them
 * (start, setup, game, history, statistics, question manager). It also resumes a saved game.
 */
public final class AppController implements StartPanel.Actions, SetupPanel.Actions, GameController.Exit,
        StatisticsPanel.Actions {

    private final QuestionService questions;
    private final HistoryRepository history;
    private final SaveSlots saves;
    private final StatisticsService statistics;
    private final AppWindow frame;
    private final Prompter prompts;
    private final StartPanel startPanel;
    private final SetupPanel setupPanel;
    private final GamePanel gamePanel;
    private final HistoryPanel historyPanel;
    private final StatisticsPanel statisticsPanel;
    private final com.eduludo.View.LearningPanel learningPanel;
    private final AdminController adminController;
    private final Random random = new SecureRandom();
    private GameController current;
    /** SRS FR-12.1 player profiles; kept in memory unless {@link #useProfiles} gives the database. */
    private com.eduludo.service.ProfileService profiles =
            new com.eduludo.service.ProfileService(com.eduludo.persistence.ProfileRepository.inMemory());
    private List<com.eduludo.Model.Profile> profileCache;
    /** The learning report; kept in memory unless {@link #useLearning} gives the database. */
    private com.eduludo.service.LearningService learning =
            new com.eduludo.service.LearningService(com.eduludo.persistence.AnswerRepository.inMemory());
    private com.eduludo.Model.QuestionHelp lastHelp = com.eduludo.Model.QuestionHelp.NONE;
    private Difficulty lastDifficulty;
    private AiLevel lastAiLevel = AiLevel.MEDIUM;
    private List<Game.PlayerSpec> lastPlayers;
    /** The statistics tables per level filter (null = all levels). */
    private final Map<Difficulty, List<ReportTableAdapter<?>>> adapters = new java.util.HashMap<>();

    public AppController(QuestionService questions, AuthService auth, HistoryRepository history,
                         SavedGameRepository savedGames) {
        this(questions, auth, history, savedGames, MainFrame::new, Prompter.SWING);
    }

    /** The application: every game is saved in a slot of its own (SRS FR-11.3). */
    public AppController(QuestionService questions, AuthService auth, HistoryRepository history, SaveSlots saves) {
        this(questions, auth, history, saves, MainFrame::new, Prompter.SWING);
    }

    /** One saved game that every save replaces (the Iteration 2 behaviour, kept for the tests). */
    public AppController(QuestionService questions, AuthService auth, HistoryRepository history,
                         SavedGameRepository savedGames, Function<Runnable, AppWindow> window, Prompter prompts) {
        this(questions, auth, history, SaveSlots.single(savedGames), window, prompts);
    }

    /**
     * @param window  creates the application window; it receives what to run when the user closes it
     * @param prompts the dialogs to show (tests pass one that answers automatically)
     */
    public AppController(QuestionService questions, AuthService auth, HistoryRepository history,
                         SaveSlots saves, Function<Runnable, AppWindow> window, Prompter prompts) {
        this.questions = questions;
        this.prompts = prompts;
        this.history = history;
        this.saves = saves;
        this.statistics = new StatisticsService(history);
        com.eduludo.View.Theme.installSwingDefaults(); // the remembered colours first: panels copy them when they are built
        this.frame = window.apply(this::exit);
        this.gamePanel = new GamePanel();
        this.startPanel = new StartPanel(this);
        this.setupPanel = new SetupPanel(this);
        this.historyPanel = new HistoryPanel(this::showStart);
        this.statisticsPanel = new StatisticsPanel(this);
        this.learningPanel = new com.eduludo.View.LearningPanel(this::showStart);
        com.eduludo.service.ExplanationBook explanations = com.eduludo.service.ExplanationBook.bundled();
        gamePanel.setExplainer(q -> explanations.explain(q).orElse(null));
        AdminPanel adminPanel = new AdminPanel();
        this.adminController = new AdminController(auth, questions, adminPanel, frame, this::showStart, prompts);
        frame.addScreen(MainFrame.START, startPanel);
        frame.addScreen(MainFrame.SETUP, setupPanel);
        frame.addScreen(MainFrame.GAME, gamePanel);
        frame.addScreen(MainFrame.HISTORY, historyPanel);
        frame.addScreen(MainFrame.STATISTICS, statisticsPanel);
        frame.addScreen(MainFrame.LEARNING, learningPanel);
        frame.addScreen(MainFrame.ADMIN, adminPanel);
    }

    public void show() {
        showStart();
        frame.open();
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
        List<SaveSlots.Entry> all;
        try {
            all = saves.list();
        } catch (RuntimeException e) {
            startPanel.setSavedGame(false, "");
            return;
        }
        if (all.isEmpty()) {
            startPanel.setSavedGame(false, "");
        } else if (all.size() == 1) {
            // A damaged file is reported when the player tries to resume it.
            startPanel.setSavedGame(true, all.get(0).snapshot().map(AppController::describe)
                    .orElse("a saved game (the file may be damaged)"));
        } else {
            startPanel.setSavedGame(true, all.size() + " saved games; the newest: " + all.get(0).snapshot()
                    .map(AppController::describe).orElse("cannot be loaded"));
        }
    }

    /** A row of the saved-games list (FR-11.3). */
    private static String row(SaveSlots.Entry e) {
        // the time of the last save, which is also the order of the list
        String when = e.lastSaved() != null
                ? e.lastSaved().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                : e.id().replaceAll("save-(\\d{4})(\\d{2})(\\d{2})-(\\d{2})(\\d{2})(\\d{2}).*", "$3/$2/$1 $4:$5");
        return "saved " + when + "  -  " + e.snapshot().map(AppController::describe).orElse("Cannot be loaded");
    }

    private static String describe(GameSnapshot s) {
        return s.difficulty().displayName() + " game of "
                + s.players().stream().map(GameSnapshot.PlayerState::name).collect(Collectors.joining(", "))
                + ", played for " + GameRecord.formatSeconds(s.elapsedSeconds());
    }

    // ------------------------------------------------------------------ learning report

    /** Uses the given answer store (the SQLite file {@code learning.db} in the game). */
    public AppController useLearning(com.eduludo.service.LearningService service) {
        this.learning = java.util.Objects.requireNonNull(service);
        return this;
    }

    @Override
    public void learningReport() {
        try {
            learningPanel.setReports(learning.reports());
        } catch (RuntimeException e) {
            learningPanel.setReports(List.of());
            prompts.error(frame.component(), "The learning report could not be read:\n" + e.getMessage());
        }
        frame.show(MainFrame.LEARNING);
    }

    /** Keeps an answer for the report. The report is an extra: if it cannot be written, the game goes on. */
    private void recordAnswer(com.eduludo.Model.Player player, com.eduludo.Model.Question question, boolean correct) {
        try {
            learning.record(player.name(), question, correct);
        } catch (RuntimeException e) {
            System.err.println("The answer was not kept for the learning report: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ player profiles (FR-12.1)

    /** Uses the given profile store (the SQLite file {@code profiles.db} in the game). */
    public AppController useProfiles(com.eduludo.service.ProfileService service) {
        this.profiles = java.util.Objects.requireNonNull(service);
        this.profileCache = null;
        return this;
    }

    @Override
    public List<com.eduludo.Model.Profile> profiles() {
        if (profileCache == null) {
            try {
                profileCache = profiles.list();
            } catch (RuntimeException e) {
                profileCache = List.of(); // profiles are optional: guest names keep working
            }
        }
        return profileCache;
    }

    @Override
    public void manageProfiles() {
        prompts.profiles(frame.component(), profileActions());
    }

    /** The actions of the profile screen; every change goes through {@link com.eduludo.service.ProfileService}. */
    com.eduludo.View.ProfilesPanel.Actions profileActions() {
        return new com.eduludo.View.ProfilesPanel.Actions() {
            @Override
            public List<com.eduludo.Model.Profile> profiles() {
                return AppController.this.profiles();
            }

            @Override
            public String create(String name, com.eduludo.Model.PlayerColor colour) {
                return change(() -> profiles.create(name, colour));
            }

            @Override
            public String changeColour(String name, com.eduludo.Model.PlayerColor colour) {
                return change(() -> profiles.changeColour(name, colour));
            }

            @Override
            public String delete(String name) {
                if (profiles.find(name).isEmpty()) {
                    return "Choose a profile to delete.";
                }
                if (!prompts.confirm(frame.component(), "Delete profile",
                        "Delete the profile \"" + name.strip() + "\"?\nThe game history is not changed.")) {
                    return null;
                }
                return change(() -> profiles.delete(name));
            }

            private String change(Runnable action) {
                try {
                    action.run();
                    return null;
                } catch (IllegalArgumentException | IllegalStateException e) {
                    return e.getMessage();
                } finally {
                    profileCache = null;
                }
            }
        };
    }

    // ------------------------------------------------------------------ start screen

    @Override
    public void newGame() {
        setupPanel.refreshStart(); // the bank may have changed in Question management (FR-1.7)
        frame.show(MainFrame.SETUP);
    }

    @Override
    public String bankProblem() {
        return questions.bankProblem();
    }

    @Override
    public void resumeGame() {
        List<SaveSlots.Entry> all = saves.list();
        if (all.isEmpty()) {
            resume(saves.newSlot());
            return;
        }
        // SRS FR-11.3: the list (Resume / Delete with confirmation) is shown for one save too.
        while (!all.isEmpty()) {
            Prompter.SaveChoice choice = prompts.chooseSave(frame.component(),
                    all.stream().map(AppController::row).toList(),
                    all.stream().map(SaveSlots.Entry::loadable).toList());
            if (choice == null || choice.index() < 0 || choice.index() >= all.size()) {
                refreshSavedGame();
                return;
            }
            SaveSlots.Entry entry = all.get(choice.index());
            if (!choice.delete()) {
                resume(saves.slot(entry.id()));
                return;
            }
            if (prompts.confirm(frame.component(), "Delete saved game", "Delete this saved game?\n" + row(entry)
                    + "\n\nThis cannot be undone.")) {
                try {
                    saves.slot(entry.id()).delete();
                } catch (RuntimeException e) {
                    prompts.error(frame.component(), "The saved game could not be deleted:\n" + e.getMessage());
                }
            }
            all = saves.list();
        }
        refreshSavedGame();
    }

    private void resume(SavedGameRepository savedGames) {
        GameSnapshot snapshot;
        Game game;
        try {
            Optional<GameSnapshot> saved = savedGames.load();
            if (saved.isEmpty()) {
                prompts.info(frame.component(), "Resume saved game", "There is no saved game.");
                refreshSavedGame();
                return;
            }
            snapshot = saved.get();
            game = Game.restore(snapshot, questions, random, System::currentTimeMillis);
        } catch (RuntimeException e) {
            if (prompts.confirm(frame.component(), "Resume saved game", "The saved game could not be opened:\n" + e.getMessage()
                    + "\n\nDelete the saved game?")) {
                savedGames.delete();
            }
            refreshSavedGame();
            return;
        }
        // The save is kept while the resumed game is played (a crash does not lose it); GameController removes it
        // when the game ends or the player leaves it without saving again.
        lastDifficulty = snapshot.difficulty();
        lastAiLevel = snapshot.aiLevel();
        lastHelp = new com.eduludo.Model.QuestionHelp(snapshot.questionHelp().seconds(), snapshot.questionHelp().fiftyFifty());
        lastPlayers = snapshot.players().stream()
                .map(p -> new Game.PlayerSpec(p.name(), p.color(), p.computer())).toList();
        play(game, savedGames);
    }

    @Override
    public void statistics() {
        levelChanged(null);
        frame.show(MainFrame.STATISTICS);
        reportSkippedRows("Statistics");
    }

    /** SRS FR-12.2 / FR-8.5: rows of the history that cannot be read are skipped and their number is shown. */
    private void reportSkippedRows(String screen) {
        int skipped;
        try {
            skipped = history.skippedRows();
        } catch (RuntimeException e) {
            return;
        }
        if (skipped > 0) {
            prompts.info(frame.component(), screen, skipped + (skipped == 1 ? " row" : " rows")
                    + " of the history file could not be read and " + (skipped == 1 ? "is" : "are")
                    + " not counted. The file was left unchanged.");
        }
    }

    @Override
    public void history() {
        try {
            historyPanel.setRecords(history.findAll());
            int skipped = history.skippedRows();
            if (skipped > 0) {
                prompts.info(frame.component(), "Game history", skipped + (skipped == 1 ? " row" : " rows")
                        + " of the history file could not be read and " + (skipped == 1 ? "is" : "are")
                        + " not shown. The file was left unchanged.");
            }
        } catch (RuntimeException e) {
            prompts.error(frame.component(), "The game history could not be read:\n" + e.getMessage());
        }
        frame.show(MainFrame.HISTORY);
    }

    @Override
    public void questionManager() {
        adminController.open();
    }

    @Override
    public void rules() {
        prompts.rules(frame.component());
    }

    @Override
    public void exit() {
        if (current != null && current.isRunning() && !current.confirmLeave("Exit")) {
            return;
        }
        if (current != null) {
            current.stop();
        }
        frame.close();
        System.exit(0);
    }

    // ------------------------------------------------------------------ statistics screen

    @Override
    public void levelChanged(Difficulty level) {
        List<GameRecord> games;
        try {
            games = statistics.games();
        } catch (RuntimeException e) {
            prompts.error(frame.component(), "The game history could not be read:\n" + e.getMessage());
            games = List.of();
        }
        // One adapter per report and level, kept between visits: it is refreshed with the latest games.
        List<ReportTableAdapter<?>> tables = adapters.get(level);
        if (tables == null) {
            tables = new ArrayList<>();
            for (StatisticsReport<?> report : statistics.reports(level)) {
                tables.add(ReportTableAdapter.of(report, games));
            }
            adapters.put(level, tables);
        } else {
            for (ReportTableAdapter<?> table : tables) {
                table.update(games);
            }
        }
        statisticsPanel.show(level, statistics.overview(games, level), tables,
                new PlayerStandingsReport(level).build(games));
    }

    // ------------------------------------------------------------------ setup screen

    @Override
    public void startGame(Difficulty difficulty, List<Game.PlayerSpec> players) {
        startGame(difficulty, lastAiLevel, players);
    }

    @Override
    public void startGame(Difficulty difficulty, AiLevel aiLevel, List<Game.PlayerSpec> players) {
        startGame(difficulty, aiLevel, com.eduludo.Model.QuestionHelp.NONE, players);
    }

    @Override
    public void startGame(Difficulty difficulty, AiLevel aiLevel, com.eduludo.Model.QuestionHelp help,
                          List<Game.PlayerSpec> players) {
        Game game;
        try {
            Game.Builder builder = Game.builder().difficulty(difficulty).aiLevel(aiLevel).questions(questions)
                    .questionHelp(help)
                    .random(random).randomFirstPlayer();
            for (Game.PlayerSpec p : players) {
                builder.addPlayer(p.name(), p.color(), p.computer());
            }
            game = builder.build();
        } catch (IllegalArgumentException e) {
            prompts.error(frame.component(), e.getMessage());
            return;
        }
        lastDifficulty = difficulty;
        lastAiLevel = aiLevel;
        lastHelp = help;
        lastPlayers = List.copyOf(players);
        play(game, saves.newSlot());
    }

    private void play(Game game, SavedGameRepository savedGames) {
        current = new GameController(game, gamePanel, new ComputerPlayer(random, game.aiLevel()), history, savedGames, this)
                .onAnswer(this::recordAnswer);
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
            setupPanel.prefill(lastDifficulty, lastAiLevel, lastPlayers);
            setupPanel.prefillHelp(lastHelp);
            startGame(lastDifficulty, lastAiLevel, lastHelp, lastPlayers);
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
