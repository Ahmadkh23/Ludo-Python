package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.persistence.HistoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static com.eduludo.Observed.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Iteration 2, F2: statistics from the history, built with the Template Method pattern. */
class StatisticsReportTest {

    private static GameRecord game(String date, Difficulty level, long seconds, String... ranking) {
        List<GameRecord.RankedPlayer> players = new ArrayList<>();
        for (int i = 0; i < ranking.length; i++) {
            players.add(new GameRecord.RankedPlayer(i + 1, ranking[i], null, false));
        }
        return new GameRecord(date, LocalDateTime.parse(date + "T10:00:00"), level, seconds, players);
    }

    private static final List<GameRecord> GAMES = List.of(
            game("2026-11-20", Difficulty.EASY, 600, "Alice", "Bob"),
            game("2026-11-21", Difficulty.EASY, 300, "Bob", "Alice", "Carol"),
            game("2026-11-25", Difficulty.MEDIUM, 1500, "Alice", "Carol"),
            game("2026-12-02", Difficulty.HARD, 2400, "Carol", "Alice", "Bob", "Dan"));

    @Test
    @DisplayName("JU-A-01 player standings count games, wins and places")
    void playerStandingsCountGamesWinsAndPlaces() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(GAMES);
        assertEquals(List.of("Alice", "Bob", "Carol", "Dan"), rows.stream().map(PlayerStandingsReport.Row::player).toList(),
                "most wins first; on equal wins the better win rate");
        PlayerStandingsReport.Row alice = rows.get(0);
        assertEquals(4, alice.games(), "games");
        assertEquals(2, alice.wins(), "wins");
        assertEquals(50, alice.winRate(), "win rate");
        assertEquals(1.5, alice.averagePlace(), "places 1, 2, 1, 2");
        assertEquals(600, alice.fastestWinSeconds(), "fastest of her wins");
        PlayerStandingsReport.Row dan = rows.get(3);
        assertEquals(0, dan.wins(), "no wins");
        assertEquals(-1, dan.fastestWinSeconds(), "never won");
    }

    @Test
    @DisplayName("JU-A-02 the level hook selects only games of that level")
    void theLevelHookSelectsOnlyGamesOfThatLevel() {
        List<PlayerStandingsReport.Row> easy = new PlayerStandingsReport(Difficulty.EASY).build(GAMES);
        assertEquals(List.of("Alice", "Bob", "Carol"), easy.stream().map(PlayerStandingsReport.Row::player).toList(),
                "only the two easy games count");
        assertEquals(Difficulty.EASY, new PlayerStandingsReport(Difficulty.EASY).level(), "level kept");
        assertTrue(new PlayerStandingsReport(Difficulty.HARD).build(List.of()).isEmpty(), "no games, no rows");
    }

    @Test
    @DisplayName("JU-A-03 level summary has one row per level in level order")
    void levelSummaryHasOneRowPerLevelInLevelOrder() {
        List<LevelSummaryReport.Row> rows = new LevelSummaryReport(null).build(GAMES);
        assertEquals(List.of(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD),
                rows.stream().map(LevelSummaryReport.Row::level).toList(), "level order");
        LevelSummaryReport.Row easy = rows.get(0);
        assertEquals(2, easy.games(), "games");
        assertEquals(2.5, easy.averagePlayers(), "2 and 3 players");
        assertEquals(450, easy.averageSeconds(), "average time");
        assertEquals(300, easy.fastestSeconds(), "fastest");
        assertEquals(600, easy.longestSeconds(), "longest");
        assertEquals("Alice (1)", easy.mostWins(), "tie between Alice and Bob: alphabetical");
    }

    @Test
    @DisplayName("JU-A-04 monthly activity puts the latest month first")
    void monthlyActivityPutsTheLatestMonthFirst() {
        List<MonthlyActivityReport.Row> rows = new MonthlyActivityReport(null).build(GAMES);
        assertEquals(List.of(YearMonth.of(2026, 12), YearMonth.of(2026, 11)),
                rows.stream().map(MonthlyActivityReport.Row::month).toList(), "newest month first");
        MonthlyActivityReport.Row november = rows.get(1);
        assertEquals(3, november.games(), "games in November");
        assertEquals(2400, november.totalSeconds(), "total time");
        assertEquals(800, november.averageSeconds(), "average time");
        assertEquals("Alice (2)", november.mostWins(), "most wins");
    }

    @Test
    @DisplayName("JU-A-05 every report describes its columns for the screen")
    void everyReportDescribesItsColumnsForTheScreen() {
        StatisticsService service = new StatisticsService(new HistoryRepository() {
            public void save(GameRecord record) { }
            public List<GameRecord> findAll() { return GAMES; }
        });
        for (StatisticsReport<?> report : service.reports(null)) {
            assertTrue(!report.title().isBlank() && !report.description().isBlank(), "title and description");
            assertTrue(report.columns().size() >= 4, report.title() + " columns");
            checkCells(report);
        }
        assertEquals(4, service.games().size(), "games come from the history repository");
    }

    private static <R> void checkCells(StatisticsReport<R> report) {
        for (R row : report.build(GAMES)) {
            for (StatisticsReport.Column<R> column : report.columns()) {
                Object value = column.value().apply(row);
                assertTrue(column.type().isInstance(value), report.title() + "." + column.name() + " = " + value);
            }
        }
    }

    @Test
    @DisplayName("JU-A-06 the overview sums up the chosen level")
    void theOverviewSumsUpTheChosenLevel() {
        StatisticsService service = new StatisticsService(null);
        StatisticsService.Overview all = service.overview(GAMES, null);
        assertEquals(4, all.games(), "games");
        assertEquals(4800, all.totalSeconds(), "total time");
        assertEquals(1200, all.averageSeconds(), "average");
        assertEquals("Alice (2 wins)", all.topPlayer(), "top player");
        assertEquals("Bob, 00:05:00", all.fastestWin(), "fastest game and its winner");
        StatisticsService.Overview none = service.overview(List.of(), Difficulty.HARD);
        assertEquals(0, none.games(), "empty history");
        assertEquals("-", none.topPlayer(), "no top player");
        assertEquals("-", none.fastestWin(), "no fastest game");
    }

    @Test
    @DisplayName("JU-A-07 the template method cannot be overridden")
    void theTemplateMethodCannotBeOverridden() throws NoSuchMethodException {
        Method build = StatisticsReport.class.getMethod("build", List.class);
        com.eduludo.Observed.record("build(): " + Modifier.toString(build.getModifiers()) + "; StatisticsReport: "
                + Modifier.toString(StatisticsReport.class.getModifiers()));
        assertTrue(Modifier.isFinal(build.getModifiers()), "build() fixes the order of the steps");
        assertTrue(Modifier.isAbstract(StatisticsReport.class.getModifiers()), "reports fill in the steps");
    }

    @Test
    @DisplayName("JU-A-08 names that differ only in case are one player")
    void namesThatDifferOnlyInCaseAreOnePlayer() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(List.of(
                game("2026-12-05", Difficulty.EASY, 100, "dana", "Omar"),
                game("2026-12-01", Difficulty.EASY, 200, "Omar", "DANA")));
        assertEquals(2, rows.size(), "Dana and Omar only");
        PlayerStandingsReport.Row dana = rows.stream().filter(r -> r.player().equalsIgnoreCase("dana")).findFirst()
                .orElseThrow();
        assertEquals(2, dana.games(), "both spellings count");
        assertEquals("dana", dana.player(), "shown as in the newest game");
    }

    @Test
    @DisplayName("JU-A-09 the overview of one level uses only that level")
    void theOverviewOfOneLevelUsesOnlyThatLevel() {
        StatisticsService.Overview easy = new StatisticsService(null).overview(GAMES, Difficulty.EASY);
        assertEquals(2, easy.games(), "two easy games");
        assertEquals(900, easy.totalSeconds(), "600 + 300");
        assertEquals(450, easy.averageSeconds(), "average");
        assertEquals("Alice (1 win)", easy.topPlayer(), "equal wins, rate and place: alphabetical; 1 win");
        assertEquals("Bob, 00:05:00", easy.fastestWin(), "fastest easy game");
    }

    @Test
    @DisplayName("JU-A-10 blank names are not counted as players")
    void blankNamesAreNotCountedAsPlayers() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(List.of(
                game("2026-12-05", Difficulty.EASY, 100, "Alice", " ")));
        assertEquals(List.of("Alice"), rows.stream().map(PlayerStandingsReport.Row::player).toList());
    }

    @Test
    @DisplayName("JU-A-11 one game gives the winner 100% and place 1")
    void oneGameGivesTheWinnerAHundredPercentAndPlaceOne() {
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(List.of(
                game("2026-12-05", Difficulty.HARD, 1234, "Kasem", "Omar")));
        assertEquals(100, rows.get(0).winRate(), "winner");
        assertEquals(1.0, rows.get(0).averagePlace());
        assertEquals(1234, rows.get(0).fastestWinSeconds());
        assertEquals(0, rows.get(1).winRate(), "second player");
        assertEquals(2.0, rows.get(1).averagePlace());
    }
}
