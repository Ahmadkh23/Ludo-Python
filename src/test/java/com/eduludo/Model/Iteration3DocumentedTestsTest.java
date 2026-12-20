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
        assertFalse(auth.isValid(s), "10:09: 5 minutes without activity");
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
}
