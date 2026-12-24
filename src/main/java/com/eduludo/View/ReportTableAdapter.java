package com.eduludo.View;

import com.eduludo.Model.GameRecord;
import com.eduludo.service.stats.StatisticsReport;

import javax.swing.table.AbstractTableModel;
import java.util.List;
import java.util.Objects;

/**
 * Adapter pattern (object adapter): lets a Swing {@link javax.swing.JTable} show any {@link StatisticsReport}.
 * <ul>
 *   <li><b>Target</b> - {@link javax.swing.table.TableModel}, the interface a JTable reads its cells from
 *       (row count, column names, value at a row and column).</li>
 *   <li><b>Adaptee</b> - {@link StatisticsReport}: it speaks in report rows and {@link StatisticsReport.Column}
 *       definitions, and knows nothing about Swing.</li>
 *   <li><b>Adapter</b> - this class. It holds a report and its rows and translates every TableModel call into
 *       a call on them.</li>
 * </ul>
 * Thanks to the adapter, the statistics code stays free of Swing (it is tested without a window), and the
 * statistics screen needs no table code per report: one adapter class serves the player, level and month reports,
 * and any report added later.
 *
 * @param <R> the row type of the adapted report
 */
public final class ReportTableAdapter<R> extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    private final transient StatisticsReport<R> report;
    private final transient List<StatisticsReport.Column<R>> columns;
    private transient List<R> rows;

    public ReportTableAdapter(StatisticsReport<R> report, List<R> rows) {
        this.report = Objects.requireNonNull(report, "report");
        this.columns = List.copyOf(report.columns());
        this.rows = List.copyOf(rows);
    }

    /** Builds the report from the games and adapts the result. */
    public static <R> ReportTableAdapter<R> of(StatisticsReport<R> report, List<GameRecord> games) {
        return new ReportTableAdapter<>(report, report.build(games));
    }

    /** Recomputes the rows from new games (for example, after the level filter changed) and refreshes the table. */
    public void update(List<GameRecord> games) {
        rows = report.build(games);
        fireTableDataChanged();
    }

    public StatisticsReport<R> report() {
        return report;
    }

    /** The adapted row behind a table row. */
    public R rowAt(int row) {
        return rows.get(row);
    }

    // ------------------------------------------------------------------ TableModel, in report terms

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).name();
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type();
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).value().apply(rows.get(row));
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
