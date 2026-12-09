package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.persistence.HistoryRepository;

import java.util.List;

/**
 * Player statistics computed from the game history. It reads the finished games once per request through
 * {@link HistoryRepository} and hands them to the {@link StatisticsReport reports}.
 */
public final class StatisticsService {

    /**
     * The headline numbers shown above the reports.
     *
     * @param topPlayer      the player with the most wins and their number of wins, or "-"
     * @param fastestWin     the quickest finished game ("name, HH:MM:SS"), or "-"
     */
    public record Overview(int games, long totalSeconds, long averageSeconds, String topPlayer, String fastestWin) {
    }

    private final HistoryRepository history;

    public StatisticsService(HistoryRepository history) {
        this.history = history;
    }

    /** Every finished game, newest first. */
    public List<GameRecord> games() {
        return history.findPlayed();
    }

    /** The reports offered on the statistics screen, limited to one level ({@code null} = all levels). */
    public List<StatisticsReport<?>> reports(Difficulty level) {
        return List.of(new PlayerStandingsReport(level), new LevelSummaryReport(level), new MonthlyActivityReport(level));
    }

    public Overview overview(List<GameRecord> games, Difficulty level) {
        List<GameRecord> selected = games.stream().filter(g -> level == null || g.difficulty() == level).toList();
        long total = selected.stream().mapToLong(GameRecord::durationSeconds).sum();
        long average = selected.isEmpty() ? 0 : Math.round((double) total / selected.size());
        List<PlayerStandingsReport.Row> standings = new PlayerStandingsReport(level).build(selected);
        String top = standings.isEmpty() || standings.get(0).wins() == 0 ? "-"
                : standings.get(0).player() + " (" + standings.get(0).wins()
                        + (standings.get(0).wins() == 1 ? " win)" : " wins)");
        String fastest = selected.stream().filter(g -> !g.ranking().isEmpty())
                .min((a, b) -> Long.compare(a.durationSeconds(), b.durationSeconds()))
                .map(g -> g.winnerName() + ", " + g.formattedDuration())
                .orElse("-");
        return new Overview(selected.size(), total, average, top, fastest);
    }
}
