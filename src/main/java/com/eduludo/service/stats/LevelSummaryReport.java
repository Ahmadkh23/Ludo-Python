package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;

import java.util.Comparator;
import java.util.List;

/** One row per level: how many games were played on it, how long they took and who won most. */
public final class LevelSummaryReport extends StatisticsReport<LevelSummaryReport.Row> {

    /**
     * The games of one level.
     *
     * @param averagePlayers average number of players per game
     */
    public record Row(Difficulty level, int games, double averagePlayers, long averageSeconds, long fastestSeconds,
                      long longestSeconds, String mostWins) {
    }

    public LevelSummaryReport(Difficulty level) {
        super(level);
    }

    @Override
    protected List<String> groupKeys(GameRecord game) {
        return List.of(game.difficulty().name());
    }

    @Override
    protected Row summarize(String key, List<GameRecord> games) {
        double players = Math.round(10.0 * games.stream().mapToInt(g -> g.ranking().size()).average().orElse(0)) / 10.0;
        long fastest = games.stream().mapToLong(GameRecord::durationSeconds).min().orElse(0);
        long longest = games.stream().mapToLong(GameRecord::durationSeconds).max().orElse(0);
        return new Row(Difficulty.valueOf(key), games.size(), players, averageSeconds(games), fastest, longest,
                mostWins(games));
    }

    @Override
    protected Comparator<Row> order() {
        return Comparator.comparing(Row::level);
    }

    @Override
    public String title() {
        return "Levels";
    }

    @Override
    public String description() {
        return "Games played on each level, how long they took, and the player with the most wins there.";
    }

    @Override
    public List<Column<Row>> columns() {
        return List.of(
                new Column<>("Level", String.class, r -> r.level().displayName()),
                new Column<>("Games", Integer.class, Row::games),
                new Column<>("Players per game", Double.class, Row::averagePlayers),
                new Column<>("Average time", String.class, r -> GameRecord.formatSeconds(r.averageSeconds())),
                new Column<>("Fastest", String.class, r -> GameRecord.formatSeconds(r.fastestSeconds())),
                new Column<>("Longest", String.class, r -> GameRecord.formatSeconds(r.longestSeconds())),
                new Column<>("Most wins", String.class, Row::mostWins));
    }
}
