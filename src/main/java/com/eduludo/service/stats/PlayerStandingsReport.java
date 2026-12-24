package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/**
 * Standings of every player in the history: games played, wins, win rate, average finishing place and
 * fastest win. The best player comes first.
 */
public final class PlayerStandingsReport extends StatisticsReport<PlayerStandingsReport.Row> {

    /**
     * One player's results.
     *
     * @param winRate         wins as a percentage of games played, 0 to 100
     * @param averagePlace    average finishing place (1 = always won)
     * @param fastestWinSeconds play time of the player's quickest win, or -1 if they never won
     */
    public record Row(String player, int games, int wins, int winRate, double averagePlace, long fastestWinSeconds) {
    }

    public PlayerStandingsReport(Difficulty level) {
        super(level);
    }

    @Override
    protected List<String> groupKeys(GameRecord game) {
        // Setup treats "Dana" and "dana" as the same name, so the statistics do too.
        return game.ranking().stream().map(GameRecord.RankedPlayer::name).filter(n -> !n.isBlank())
                .map(PlayerStandingsReport::key).toList();
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    protected Row summarize(String player, List<GameRecord> games) {
        int wins = 0;
        int places = 0;
        OptionalLong fastest = OptionalLong.empty();
        String shown = null; // the spelling of the newest game in the list
        for (GameRecord g : games) {
            for (GameRecord.RankedPlayer p : g.ranking()) {
                if (key(p.name()).equals(player)) {
                    if (shown == null) {
                        shown = p.name().strip();
                    }
                    places += p.place();
                    if (p.place() == 1) {
                        wins++;
                        if (fastest.isEmpty() || g.durationSeconds() < fastest.getAsLong()) {
                            fastest = OptionalLong.of(g.durationSeconds());
                        }
                    }
                    break;
                }
            }
        }
        int rate = (int) Math.round(100.0 * wins / games.size());
        double averagePlace = Math.round(10.0 * places / games.size()) / 10.0;
        return new Row(shown == null ? player : shown, games.size(), wins, rate, averagePlace, fastest.orElse(-1));
    }

    @Override
    protected Comparator<Row> order() {
        return Comparator.comparingInt(Row::wins).reversed()
                .thenComparing(Comparator.comparingInt(Row::winRate).reversed())
                .thenComparingDouble(Row::averagePlace)
                .thenComparing(Row::player, String.CASE_INSENSITIVE_ORDER);
    }

    @Override
    public String title() {
        return "Players";
    }

    @Override
    public String description() {
        return "Wins, win rate and average finishing place of every player. The best player is on top.";
    }

    @Override
    public List<Column<Row>> columns() {
        return List.of(
                new Column<>("Player", String.class, Row::player),
                new Column<>("Games", Integer.class, Row::games),
                new Column<>("Wins", Integer.class, Row::wins),
                new Column<>("Win rate", String.class, r -> r.winRate() + "%"),
                new Column<>("Average place", Double.class, Row::averagePlace),
                new Column<>("Fastest win", String.class,
                        r -> r.fastestWinSeconds() < 0 ? "-" : GameRecord.formatSeconds(r.fastestWinSeconds())));
    }
}
