package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** One row per month: how much was played and who won most. The latest month comes first. */
public final class MonthlyActivityReport extends StatisticsReport<MonthlyActivityReport.Row> {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    /** The games of one calendar month. */
    public record Row(YearMonth month, int games, long totalSeconds, long averageSeconds, String mostWins) {
    }

    public MonthlyActivityReport(Difficulty level) {
        super(level);
    }

    @Override
    protected List<String> groupKeys(GameRecord game) {
        return List.of(YearMonth.from(game.startedAt()).toString());
    }

    @Override
    protected Row summarize(String key, List<GameRecord> games) {
        long total = games.stream().mapToLong(GameRecord::durationSeconds).sum();
        return new Row(YearMonth.parse(key), games.size(), total, averageSeconds(games), mostWins(games));
    }

    @Override
    protected Comparator<Row> order() {
        return Comparator.comparing(Row::month).reversed();
    }

    @Override
    public String title() {
        return "Months";
    }

    @Override
    public String description() {
        return "How many games were played each month, for how long, and who won most. The latest month is first.";
    }

    @Override
    public List<Column<Row>> columns() {
        return List.of(
                new Column<>("Month", String.class, r -> r.month().format(LABEL)),
                new Column<>("Games", Integer.class, Row::games),
                new Column<>("Total time", String.class, r -> GameRecord.formatSeconds(r.totalSeconds())),
                new Column<>("Average time", String.class, r -> GameRecord.formatSeconds(r.averageSeconds())),
                new Column<>("Most wins", String.class, Row::mostWins));
    }
}
