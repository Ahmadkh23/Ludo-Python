package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Template Method pattern: every statistics report is made from the game history in the same four steps,
 * and only the details of the steps differ from report to report.
 * <ol>
 *   <li><b>select</b> the games the report looks at - hook {@link #includes(GameRecord)}; by default the games
 *       of the chosen level, or all games;</li>
 *   <li><b>group</b> them - {@link #groupKeys(GameRecord)} (per player, per level, per month, ...);</li>
 *   <li><b>summarise</b> each group into one row - {@link #summarize(String, List)};</li>
 *   <li><b>order</b> the rows - hook {@link #order()}.</li>
 * </ol>
 * {@link #build(List)} is the template method. It is {@code final}, so no report can skip or reorder the steps:
 * a new report only writes the parts that make it different (see {@link PlayerStandingsReport},
 * {@link LevelSummaryReport}, {@link MonthlyActivityReport}).
 *
 * @param <R> the type of one row of the report
 */
public abstract class StatisticsReport<R> {

    /** One column of the report: its heading, the type of its values, and how to read the value from a row. */
    public record Column<R>(String name, Class<?> type, Function<R, Object> value) {

        public Column {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
        }
    }

    private final Difficulty level;

    /** @param level only games of this level, or {@code null} for all levels */
    protected StatisticsReport(Difficulty level) {
        this.level = level;
    }

    /** The level this report is limited to, or {@code null} for all levels. */
    public Difficulty level() {
        return level;
    }

    /** The template method: select, group, summarise and order. */
    public final List<R> build(List<GameRecord> games) {
        Map<String, List<GameRecord>> groups = new LinkedHashMap<>();
        for (GameRecord game : games) {
            if (!includes(game)) {
                continue;
            }
            for (String key : groupKeys(game)) {
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(game);
            }
        }
        List<R> rows = new ArrayList<>();
        for (Map.Entry<String, List<GameRecord>> group : groups.entrySet()) {
            rows.add(summarize(group.getKey(), List.copyOf(group.getValue())));
        }
        rows.sort(order());
        return List.copyOf(rows);
    }

    /** Step 1 (hook): whether a game counts for this report. By default: every game of the chosen level. */
    protected boolean includes(GameRecord game) {
        return level == null || game.difficulty() == level;
    }

    /** Step 2: the group(s) a game belongs to. A game can be in several groups (for example, every player in it). */
    protected abstract List<String> groupKeys(GameRecord game);

    /** Step 3: one row that sums up all the games of a group. */
    protected abstract R summarize(String key, List<GameRecord> games);

    /** Step 4 (hook): the order of the rows. By default the order in which the groups were first met. */
    protected Comparator<R> order() {
        return (a, b) -> 0;
    }

    /** Short name of the report, shown on its tab. */
    public abstract String title();

    /** One sentence that explains what the report shows. */
    public abstract String description();

    /** The columns of the report, in display order. */
    public abstract List<Column<R>> columns();

    // ------------------------------------------------------------------ helpers shared by the reports

    /** Average play time of the games, in whole seconds. */
    protected static long averageSeconds(List<GameRecord> games) {
        return Math.round(games.stream().mapToLong(GameRecord::durationSeconds).average().orElse(0));
    }

    /** The player who won most of these games (ties: the name first in alphabetical order), or "-". */
    protected static String mostWins(List<GameRecord> games) {
        Map<String, Integer> wins = new LinkedHashMap<>();
        for (GameRecord g : games) {
            if (!g.ranking().isEmpty()) {
                wins.merge(g.winnerName(), 1, Integer::sum);
            }
        }
        return wins.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .orElse("-");
    }
}
