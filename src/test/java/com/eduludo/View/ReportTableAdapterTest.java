package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.service.stats.LevelSummaryReport;
import com.eduludo.service.stats.PlayerStandingsReport;
import org.junit.jupiter.api.Test;

import javax.swing.event.TableModelEvent;
import javax.swing.table.TableModel;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Iteration 2, F3: the Adapter turns a statistics report into the TableModel a JTable needs. */
class ReportTableAdapterTest {

    private static GameRecord game(Difficulty level, long seconds, String... ranking) {
        List<GameRecord.RankedPlayer> players = new ArrayList<>();
        for (int i = 0; i < ranking.length; i++) {
            players.add(new GameRecord.RankedPlayer(i + 1, ranking[i], null, false));
        }
        return new GameRecord("x", LocalDateTime.of(2026, 11, 20, 10, 0), level, seconds, players);
    }

    private static final List<GameRecord> GAMES = List.of(
            game(Difficulty.EASY, 600, "Alice", "Bob"),
            game(Difficulty.MEDIUM, 300, "Bob", "Alice"),
            game(Difficulty.MEDIUM, 900, "Bob", "Carol"));

    @Test
    void theAdapterAnswersTableQuestionsFromTheReport() {
        PlayerStandingsReport report = new PlayerStandingsReport(null);
        TableModel table = ReportTableAdapter.of(report, GAMES);
        assertEquals(3, table.getRowCount(), "one row per player");
        assertEquals(report.columns().size(), table.getColumnCount(), "one column per report column");
        assertEquals("Player", table.getColumnName(0), "heading");
        assertEquals(Integer.class, table.getColumnClass(2), "wins are numbers");
        assertEquals("Bob", table.getValueAt(0, 0), "best player first");
        assertEquals(2, table.getValueAt(0, 2), "Bob's wins");
        assertEquals("67%", table.getValueAt(0, 3), "Bob's win rate");
        assertEquals("00:05:00", table.getValueAt(0, 5), "Bob's fastest win");
        assertFalse(table.isCellEditable(0, 0), "statistics are read-only");
    }

    @Test
    void oneAdapterClassServesEveryReport() {
        ReportTableAdapter<LevelSummaryReport.Row> adapter = ReportTableAdapter.of(new LevelSummaryReport(null), GAMES);
        assertEquals(2, adapter.getRowCount(), "easy and medium");
        assertEquals("Medium", adapter.getValueAt(1, 0), "level name");
        assertEquals(Difficulty.MEDIUM, adapter.rowAt(1).level(), "the adapted row is reachable");
        assertEquals("Levels", adapter.report().title(), "the adapted report is reachable");
    }

    @Test
    void updateRecomputesTheRowsAndTellsTheTable() {
        PlayerStandingsReport report = new PlayerStandingsReport(null);
        ReportTableAdapter<PlayerStandingsReport.Row> adapter = new ReportTableAdapter<>(report, List.of());
        assertEquals(0, adapter.getRowCount(), "empty at first");
        List<TableModelEvent> events = new ArrayList<>();
        adapter.addTableModelListener(events::add);
        adapter.update(GAMES);
        assertEquals(3, adapter.getRowCount(), "rows after the update");
        assertEquals(1, events.size(), "the JTable is told to repaint");
        assertSame(adapter, events.get(0).getSource(), "event from the adapter");
    }
}
