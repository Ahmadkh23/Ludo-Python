package com.eduludo.Model;

import com.eduludo.persistence.CsvHistoryRepository;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.security.AdminSession;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.service.stats.PlayerStandingsReport;
import com.eduludo.service.stats.StatisticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.eduludo.Observed.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static com.eduludo.Observed.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The test cases of the Iteration 3 tests document (python_tests_3iteration): 8 white-box tests (WB-…) and
 * 8 black-box tests (BB-…), two per team member. Each test runs exactly the input of the document and checks its
 * expected output.
 */
class Iteration3DocumentedTestsTest {

    private static final String HEADER = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,"
            + "2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)";
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);

    private static Path history(String... rows) throws Exception {
        Path file = Files.createTempDirectory("eduludo-doc").resolve("history.csv");
        StringBuilder text = new StringBuilder(HEADER).append('\n');
        for (String row : rows) {
            text.append(row).append('\n');
        }
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    private static GameRecord game(Difficulty level, String... names) {
        List<GameRecord.RankedPlayer> ranking = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            ranking.add(new GameRecord.RankedPlayer(i + 1, names[i], null, false));
        }
        return new GameRecord("x", START, level, 300, ranking);
    }

    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static Question q(int id, QuestionLevel level) {
        return new Question(id, level, "Topic", "Question " + id, List.of("a" + id, "b", "c", "d"), 0);
    }

    /** A question bank with the given number of questions per level and a logged-in admin. */
    private static final class Bank {
        final QuestionService service;
        final AdminSession session;

        Bank(int easy, int medium, int hard) throws Exception {
            List<Question> stored = new ArrayList<>();
            int id = 1;
            int[] counts = {easy, medium, hard};
            for (QuestionLevel level : QuestionLevel.values()) {
                for (int i = 0; i < counts[level.ordinal()]; i++) {
                    stored.add(q(id++, level));
                }
            }
            QuestionRepository repo = new QuestionRepository() {
                @Override
                public List<Question> loadAll() {
                    return new ArrayList<>(stored);
                }

                @Override
                public void saveAll(List<Question> questions) {
                    stored.clear();
                    stored.addAll(questions);
                }
            };
            AuthService auth = new AuthService(Files.createTempDirectory("doc").resolve("admin.properties"),
                    Clock.systemUTC(), 1000);
            auth.createAdmin("secret123".toCharArray());
            session = auth.login("secret123".toCharArray());
            service = new QuestionService(repo, auth, new Random(1));
        }
    }

    // ================================================================== white box

    @Test
    @DisplayName("WB-M1 a seat saved with the flag but no count misses one turn (path 1-3-4-5-E)")
    void wbM1() {
        GameSnapshot.PlayerState seat = new GameSnapshot.PlayerState("Dana", PlayerColor.RED, false, true,
                List.of(-1, -1, -1, -1), 0);
        assertEquals(1, seat.turnsToMiss());
        assertTrue(seat.skipNextTurn());
    }

    @Test
    @DisplayName("WB-M2 a player with one missed turn is skipped once (path 1-2-3-4-5-6-2-3-4-5-7-E)")
    void wbM2() {
        ScriptedDice die = new ScriptedDice(6, "Normal").then(2, 2);
        Game g = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY)).normalDie(die).clock(() -> 0L)
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
        Player red = g.players().get(0);
        Player green = g.players().get(1);
        g.roll();                       // Red has no move: Green's turn
        g.surpriseLoseNextTurn(red);    // Red must miss 1 turn
        g.roll();                       // Green has no move: nextTurn() runs
        assertEquals(green, g.currentPlayer(), "Red is skipped, Green rolls again");
        assertEquals(0, red.turnsToMiss(), "the missed turn is used up");
    }

    @Test
    @DisplayName("WB-A1 one easy win gives 'Alice (1 win)' (path 1-2-3-5-6-8)")
    void wbA1() {
        List<GameRecord> games = List.of(game(Difficulty.EASY, "Alice", "Bob"),
                game(Difficulty.HARD, "Carol", "Alice"));
        assertEquals("Alice (1 win)", new StatisticsService(null).overview(games, Difficulty.EASY).topPlayer());
    }

    @Test
    @DisplayName("WB-A2 the template method skips the hard game and groups the easy one (100% statements)")
    void wbA2() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(Difficulty.EASY).build(List.of(
                game(Difficulty.HARD, "Carol", "Dan"), game(Difficulty.EASY, "Alice", "Bob")));
        assertEquals(List.of("Alice", "Bob"), rows.stream().map(PlayerStandingsReport.Row::player).toList());
        assertEquals(1, rows.get(0).wins());
    }

    @Test
    @DisplayName("WB-O1 the duration 00:61:00 is refused and the row skipped (path 1-2-4-5-6)")
    void wbO1() throws Exception {
        CsvHistoryRepository repo = new CsvHistoryRepository(history("1,easy,01/12/2026;10:00:00,Ann,Bob,,,00:61:00"));
        assertEquals(0, repo.findAll().size());
        assertEquals(1, repo.skippedRows());
    }

    @Test
    @DisplayName("WB-O2 ids 7, a blank line, x and 3 give the next id 8")
    void wbO2() throws Exception {
        Path file = history("7,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00", "", "x,damaged",
                "3,easy,01/12/2026;11:00:00,Ann,Bob,,,00:10:00");
        new CsvHistoryRepository(file).save(new GameRecord("x", START, Difficulty.EASY, 60, List.of(
                new GameRecord.RankedPlayer(1, "Cy", null, false), new GameRecord.RankedPlayer(2, "Dee", null, false))));
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        com.eduludo.Observed.record("new last row: " + lines.get(lines.size() - 1));
        assertTrue(lines.get(lines.size() - 1).startsWith("8,easy,"), lines.get(lines.size() - 1));
    }

    @Test
    @DisplayName("WB-K1 moving a medium question to easy is refused when 10 medium are left (path 1-2-3-1-2-3-4-5)")
    void wbK1() throws Exception {
        Bank bank = new Bank(10, 10, 15);
        Question medium = bank.service.find(bank.session, 11);
        assertEquals(QuestionLevel.MEDIUM, medium.level());
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> bank.service.update(bank.session, new Question(11, QuestionLevel.EASY, medium.topic(),
                        medium.text(), medium.options(), medium.correctIndex())));
        assertEquals("At least 10 Medium questions must remain (there would be 9).", e.getMessage());
        assertEquals(QuestionLevel.MEDIUM, bank.service.find(bank.session, 11).level(), "nothing saved");
    }

    @Test
    @DisplayName("WB-K2 a session idle for 5 minutes is closed (path 1-3-4-6-7-8)")
    void wbK2() throws Exception {
        TestClock clock = new TestClock();
        AuthService auth = new AuthService(Files.createTempDirectory("doc").resolve("admin.properties"), clock, 1000);
        auth.createAdmin("secret123".toCharArray());
        AdminSession s = auth.login("secret123".toCharArray()); // 10:00
        clock.now = clock.now.plus(Duration.ofMinutes(4));
        assertTrue(auth.isValid(s), "10:04 last action");
        clock.now = clock.now.plus(Duration.ofMinutes(5));
        boolean at1009 = auth.isValid(s);
        com.eduludo.Observed.record("isValid at 10:09 = " + at1009 + ", session removed = " + auth.hasExpired(s));
        assertFalse(at1009, "10:09: 5 minutes without activity");
        assertTrue(auth.hasExpired(s), "the session was removed");
        clock.now = clock.now.minus(Duration.ofMinutes(5));
        assertFalse(auth.isValid(s), "a removed session stays closed, even at 10:04 again");
    }

    // ================================================================== black box

    @Test
    @DisplayName("BB-M1 FR-11.1 saving after the roll (choosing a move) is refused")
    void bbM1() {
        Game g = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(6)).clock(() -> 0L)
                .addPlayer("Ann", PlayerColor.RED, false).addPlayer("Bob", PlayerColor.GREEN, false).build();
        g.roll();
        assertEquals(Phase.CHOOSING_MOVE, g.phase());
        assertThrows(IllegalStateException.class, g::createSnapshot);
        assertEquals(Phase.CHOOSING_MOVE, g.phase(), "the game goes on unchanged: no snapshot was made");
    }

    @Test
    @DisplayName("BB-M2 FR-6.5 two 'miss a turn' surprises make the player miss two turns")
    void bbM2() {
        Game g = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(2, 2, 2, 2)).clock(() -> 0L)
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
        Player red = g.players().get(0);
        g.roll();
        g.surpriseLoseNextTurn(red);
        g.surpriseLoseNextTurn(red);
        g.roll();
        g.roll();
        assertEquals(g.players().get(1), g.currentPlayer(), "Green plays three times in a row");
        g.roll();
        assertEquals(red, g.currentPlayer(), "then Red plays again");
    }

    @Test
    @DisplayName("BB-A1 FR-8.5 the History filter 'DANA' shows the 2 games of Dana and dana2")
    void bbA1() throws Exception {
        int[] rows = new int[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            com.eduludo.View.HistoryPanel panel = new com.eduludo.View.HistoryPanel(() -> { });
            panel.setRecords(List.of(game(Difficulty.EASY, "Dana", "Omar"), game(Difficulty.HARD, "Kasem", "dana2"),
                    game(Difficulty.EASY, "Ahmad", "Kasem")));
            List<java.awt.Component> all = new ArrayList<>();
            collect(panel, all);
            all.stream().filter(c -> "playerFilter".equals(c.getName())).map(javax.swing.JTextField.class::cast)
                    .findFirst().orElseThrow().setText("DANA");
            rows[0] = all.stream().filter(javax.swing.JTable.class::isInstance).map(javax.swing.JTable.class::cast)
                    .findFirst().orElseThrow().getRowCount();
        });
        assertEquals(2, rows[0]);
    }

    private static void collect(java.awt.Component c, List<java.awt.Component> out) {
        out.add(c);
        if (c instanceof java.awt.Container container) {
            for (java.awt.Component child : container.getComponents()) {
                collect(child, out);
            }
        }
    }

    @Test
    @DisplayName("BB-A2 FR-12.2 'dana' and 'DANA' are one player with 2 games")
    void bbA2() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(List.of(
                game(Difficulty.EASY, "dana", "Omar"), game(Difficulty.EASY, "Omar", "DANA")));
        PlayerStandingsReport.Row dana = rows.stream().filter(r -> r.player().equalsIgnoreCase("dana"))
                .findFirst().orElseThrow();
        assertEquals(2, rows.size());
        assertEquals(2, dana.games());
        assertEquals(50, dana.winRate());
        assertEquals(1.5, dana.averagePlace());
    }

    @Test
    @DisplayName("BB-O1 FR-9.3 an empty history gives the first game id 1")
    void bbO1() throws Exception {
        Path file = history();
        new CsvHistoryRepository(file).save(game(Difficulty.MEDIUM, "Ann", "Bob"));
        com.eduludo.Observed.record("new row: " + Files.readAllLines(file, StandardCharsets.UTF_8).get(1));
        assertTrue(Files.readAllLines(file, StandardCharsets.UTF_8).get(1).startsWith("1,medium,"));
    }

    @Test
    @DisplayName("BB-O2 FR-1.2 the name 'A,B' is refused and nothing is written")
    void bbO2() throws Exception {
        Path file = history();
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        assertThrows(IllegalArgumentException.class, () -> repo.save(game(Difficulty.EASY, "A,B", "Bob")));
        assertEquals(1, Files.readAllLines(file, StandardCharsets.UTF_8).size(), "only the header");
    }

    @Test
    @DisplayName("BB-K1 FR-10.2 a 65-character password is refused")
    void bbK1() {
        String p65 = "a1".repeat(32) + "a";
        assertEquals(65, p65.length());
        assertEquals("The password can have at most 64 characters.", AuthService.validateNewPassword(p65.toCharArray()));
    }

    @Test
    @DisplayName("BB-K2 FR-10.4 a question text of 1,001 characters is refused")
    void bbK2() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new Question(1,
                QuestionLevel.EASY, "Testing", "x".repeat(1001), List.of("a", "b", "c", "d"), 0));
        assertEquals("The question text can have at most 1000 characters", e.getMessage());
    }

    // ------------------------------------------------------------------ the other classes of BB-M2, BB-A2, BB-K2

    @Test
    @DisplayName("BB-M2 EC1, EC2, EC4: no miss plays normally, one miss skips one turn, a negative count is refused")
    void bbM2OtherClasses() {
        Game g = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(2, 2, 2, 2)).clock(() -> 0L)
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false).build();
        Player red = g.players().get(0);
        Player green = g.players().get(1);
        g.roll();                                   // EC1: Red has 0 turns to miss, so Green is next
        assertEquals(green, g.currentPlayer());
        g.surpriseLoseNextTurn(red);                // EC2: one turn to miss
        g.roll();                                   // Green
        assertEquals(green, g.currentPlayer(), "Red's turn is skipped once");
        g.roll();
        assertEquals(red, g.currentPlayer(), "then Red plays again");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,   // EC4
                () -> new GameSnapshot.PlayerState("Red", PlayerColor.RED, false, false, List.of(-1, -1, -1, -1), -1));
        assertEquals("Turns to miss cannot be negative", e.getMessage());
    }

    @Test
    @DisplayName("BB-A2 EC1, EC3, EC4, EC5: same name one player, other names two players, damaged rows skipped")
    void bbA2OtherClasses() throws Exception {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(List.of(
                game(Difficulty.EASY, "dana", "Omar"), game(Difficulty.EASY, "dana", "Kasem")));
        assertEquals(3, rows.size(), "EC1 dana twice is one player; EC3 Omar and Kasem are two more");
        assertEquals(2, rows.stream().filter(r -> r.player().equals("dana")).findFirst().orElseThrow().games());
        Path file = history("1,easy,01/12/2026;10:00:00,dana,Omar,,,00:05:00",       // EC4 readable
                "2,easy,not-a-date,dana,Omar,,,00:05:00");                          // EC5 damaged
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        assertEquals(1, repo.findAll().size(), "the readable row is counted");
        assertEquals(1, repo.skippedRows(), "the damaged row is skipped and counted");
    }

    @Test
    @DisplayName("BB-K2 EC1, EC4, EC6, EC8, EC10: empty text, empty or long answer, equal answers and empty topic are refused")
    void bbK2OtherClasses() throws Exception {
        assertEquals("Question text must not be empty", assertThrows(IllegalArgumentException.class,
                () -> new Question(1, QuestionLevel.EASY, "Testing", "", List.of("a", "b", "c", "d"), 0)).getMessage());
        assertEquals("Answers must not be empty", assertThrows(IllegalArgumentException.class,
                () -> new Question(1, QuestionLevel.EASY, "Testing", "Q?", List.of("", "b", "c", "d"), 0)).getMessage());
        assertEquals("An answer can have at most 300 characters", assertThrows(IllegalArgumentException.class,
                () -> new Question(1, QuestionLevel.EASY, "Testing", "Q?", List.of("a".repeat(301), "b", "c", "d"), 0))
                .getMessage());
        assertEquals("The 4 answers must be different from each other", assertThrows(IllegalArgumentException.class,
                () -> new Question(1, QuestionLevel.EASY, "Testing", "Q?", List.of("a", "A", "c", "d"), 0)).getMessage());
        Bank bank = new Bank(10, 10, 10);
        assertEquals("Topic must not be empty", assertThrows(IllegalArgumentException.class,
                () -> bank.service.add(bank.session, new Question(0, QuestionLevel.EASY, "", "Q?",
                        List.of("a", "b", "c", "d"), 0))).getMessage());
    }

    // ------------------------------------------------------------------ further white-box cases (full coverage)

    @Test
    @DisplayName("WB-M1 cases 2-3: a negative count is refused (e1, e7); 2 turns without the flag stay 2 (e2, e4, e6)")
    void wbM1Cases() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new GameSnapshot.PlayerState(
                "Dana", PlayerColor.RED, false, false, List.of(-1, -1, -1, -1), -1));
        assertEquals("Turns to miss cannot be negative", e.getMessage());
        GameSnapshot.PlayerState seat = new GameSnapshot.PlayerState("Dana", PlayerColor.RED, false, false,
                List.of(-1, -1, -1, -1), 2);
        assertEquals(2, seat.turnsToMiss());
        assertTrue(seat.skipNextTurn(), "the flag follows the count");
    }

    @Test
    @DisplayName("WB-M2 case 2: a finished player is passed over (e5)")
    void wbM2Cases() throws Exception {
        Game base = Game.builder().difficulty(Difficulty.EASY).random(new Random(1)).clock(() -> 0L)
                .addPlayer("Red", PlayerColor.RED, false).addPlayer("Green", PlayerColor.GREEN, false)
                .addPlayer("Blue", PlayerColor.BLUE, false).build();
        GameSnapshot snap = base.createSnapshot();
        int finish = base.board().finishIndex();
        List<GameSnapshot.PlayerState> seats = new ArrayList<>(snap.players());
        GameSnapshot.PlayerState green = seats.get(1);
        seats.set(1, new GameSnapshot.PlayerState(green.name(), green.color(), false, false,
                List.of(finish, finish, finish, finish)));
        Game g = Game.restore(new GameSnapshot(1, snap.difficulty(), 0, 0, 0, 0, false, false, false, seats,
                List.of(PlayerColor.GREEN), snap.specialSquares()), null, new Random(3), () -> 0L);
        int rolls = 0;
        while (g.currentPlayer() == g.players().get(0) && rolls++ < 20) {
            g.roll();
            if (g.phase() != Phase.WAITING_FOR_ROLL) {   // Red rolled a 6: let Red move, then go on
                g.choose(g.options().get(0));
            }
        }
        assertEquals("Blue", g.currentPlayer().name(), "after Red, the finished Green is passed over");
    }

    @Test
    @DisplayName("WB-A1 cases 2-4: no games '-' (e2), only a blank winner '-' (e4), two wins 'Alice (2 wins)' (e7)")
    void wbA1Cases() {
        StatisticsService service = new StatisticsService(null);
        assertEquals("-", service.overview(List.of(), Difficulty.EASY).topPlayer());
        assertEquals("-", service.overview(List.of(game(Difficulty.EASY, " ", "Bob")), Difficulty.EASY).topPlayer());
        assertEquals("Alice (2 wins)", service.overview(List.of(game(Difficulty.EASY, "Alice", "Bob"),
                game(Difficulty.EASY, "Alice", "Carol")), Difficulty.EASY).topPlayer());
    }

    @Test
    @DisplayName("WB-O1 cases 2-5: 00:10 (e2, e7), 01:02:05 (e6, e9), aa:00:00 (e10), too many hours (e11)")
    void wbO1Cases() throws Exception {
        CsvHistoryRepository repo = new CsvHistoryRepository(history(
                "1,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10",
                "2,easy,01/12/2026;10:00:00,Ann,Bob,,,01:02:05",
                "3,easy,01/12/2026;10:00:00,Ann,Bob,,,aa:00:00",
                "4,easy,01/12/2026;10:00:00,Ann,Bob,,,9223372036854775807:00:00"));
        List<GameRecord> read = repo.findAll();
        assertEquals(1, read.size(), "only 01:02:05 is readable");
        assertEquals(3725L, read.get(0).durationSeconds());
        assertEquals(3, repo.skippedRows());
    }

    @Test
    @DisplayName("WB-K1 case 2: a level already below 10 that does not shrink is allowed (e6, e7)")
    void wbK1Cases() throws Exception {
        Bank bank = new Bank(5, 10, 15);
        Question easy = bank.service.find(bank.session, 1);
        bank.service.update(bank.session, new Question(1, QuestionLevel.EASY, easy.topic(), "Changed text?",
                easy.options(), easy.correctIndex()));
        assertEquals("Changed text?", bank.service.find(bank.session, 1).text(), "saved");
    }

    @Test
    @DisplayName("WB-K2 cases 2-4: no session (e1), a logged-out session (e4), an active session (e8)")
    void wbK2Cases() throws Exception {
        TestClock clock = new TestClock();
        AuthService auth = new AuthService(Files.createTempDirectory("doc").resolve("admin.properties"), clock, 1000);
        auth.createAdmin("secret123".toCharArray());
        assertFalse(auth.isValid(null), "no session");
        AdminSession old = auth.login("secret123".toCharArray());
        auth.logout(old);
        assertFalse(auth.isValid(old), "the token is no longer known");
        AdminSession s = auth.login("secret123".toCharArray());
        clock.now = clock.now.plus(Duration.ofMinutes(4));
        assertTrue(auth.isValid(s), "4 minutes after the last action: still valid");
    }

    // ------------------------------------------------------------------ the other classes of BB-M1, BB-A1, BB-K1, BB-O2

    @Test
    @DisplayName("BB-M1 EC3: a finished game cannot be saved")
    void bbM1OtherClasses() throws Exception {
        Bank bank = new Bank(10, 10, 10);
        Game g = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY)).questions(bank.service)
                .random(new Random(21)).clock(() -> 0L)
                .addPlayer("Ann", PlayerColor.RED, true).addPlayer("Bob", PlayerColor.GREEN, true).build();
        com.eduludo.Model.ai.ComputerPlayer ai = new com.eduludo.Model.ai.ComputerPlayer(new Random(8));
        for (int i = 0; i < 200_000 && !g.isOver(); i++) {
            switch (g.phase()) {
                case WAITING_FOR_ROLL -> g.roll();
                case CHOOSING_MOVE -> g.choose(ai.chooseMove(g));
                case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
                case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
                default -> throw new IllegalStateException("unexpected phase " + g.phase());
            }
        }
        assertTrue(g.isOver(), "the game was played to the end");
        assertFalse(g.canSave(), "EC3: game over");
        assertThrows(IllegalStateException.class, g::createSnapshot);
    }

    @Test
    @DisplayName("BB-A1 EC1, EC3, EC5: empty text shows all, 'zz' shows none, 'DANA' with Hard shows 1")
    void bbA1OtherClasses() throws Exception {
        int[] rows = new int[3];
        String[] summary = new String[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            com.eduludo.View.HistoryPanel panel = new com.eduludo.View.HistoryPanel(() -> { });
            panel.setRecords(List.of(game(Difficulty.EASY, "Dana", "Omar"), game(Difficulty.HARD, "Kasem", "dana2"),
                    game(Difficulty.EASY, "Ahmad", "Kasem")));
            List<java.awt.Component> all = new ArrayList<>();
            collect(panel, all);
            javax.swing.JTextField name = all.stream().filter(c -> "playerFilter".equals(c.getName()))
                    .map(javax.swing.JTextField.class::cast).findFirst().orElseThrow();
            javax.swing.JTable table = all.stream().filter(javax.swing.JTable.class::isInstance)
                    .map(javax.swing.JTable.class::cast).findFirst().orElseThrow();
            @SuppressWarnings("unchecked")
            javax.swing.JComboBox<String> level = all.stream().filter(javax.swing.JComboBox.class::isInstance)
                    .map(javax.swing.JComboBox.class::cast).findFirst().orElseThrow();
            name.setText("");
            rows[0] = table.getRowCount();                  // EC1
            name.setText("zz");
            rows[1] = table.getRowCount();                  // EC3
            summary[0] = all.stream().filter(javax.swing.JLabel.class::isInstance).map(c -> ((javax.swing.JLabel) c)
                    .getText()).filter(t -> t != null && t.contains("No games match")).findFirst().orElse("");
            name.setText("DANA");
            level.setSelectedItem("Hard");
            rows[2] = table.getRowCount();                  // EC5
        });
        assertEquals(3, rows[0], "EC1: all games");
        assertEquals(0, rows[1], "EC3: no games");
        assertEquals("No games match this filter.", summary[0]);
        assertEquals(1, rows[2], "EC5: only the hard game of dana2");
    }

    @Test
    @DisplayName("BB-K1 EC5: when a password exists, a second one cannot be created (the login is asked)")
    void bbK1OtherClasses() throws Exception {
        AuthService auth = new AuthService(Files.createTempDirectory("doc").resolve("admin.properties"),
                Clock.systemUTC(), 1000);
        assertFalse(auth.isConfigured(), "EC4: first use");
        auth.createAdmin("secret123".toCharArray());
        assertTrue(auth.isConfigured());
        assertThrows(RuntimeException.class, () -> auth.createAdmin("other1234".toCharArray()));
    }

    @Test
    @DisplayName("BB-O2 EC2, EC3, EC6: blank, 21-character and same-name-other-case names are refused by the game")
    void bbO2OtherClasses() {
        assertThrows(IllegalArgumentException.class, () -> Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .addPlayer("   ", PlayerColor.RED, false).addPlayer("Bob", PlayerColor.GREEN, false).build());
        IllegalArgumentException tooLong = assertThrows(IllegalArgumentException.class, () -> Game.builder()
                .board(BoardFactory.createLayout(Difficulty.EASY)).addPlayer("x".repeat(21), PlayerColor.RED, false)
                .addPlayer("Bob", PlayerColor.GREEN, false).build());
        assertEquals("Names can have at most 20 characters", tooLong.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .addPlayer("Player 2", PlayerColor.RED, false).addPlayer("player 2", PlayerColor.GREEN, false).build());
    }
}
