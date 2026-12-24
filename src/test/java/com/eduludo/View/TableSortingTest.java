package com.eduludo.View;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** SRS FR-12.2: clicking a column header sorts the values as values, not as text. */
public class TableSortingTest {

    private static List<String> sorted(String... cells) {
        List<String> list = new ArrayList<>(List.of(cells));
        list.sort(TableSorting.BY_VALUE);
        return list;
    }

    @Test
    @DisplayName("FR-12.2 win rates sort as numbers: 9% < 33% < 100%")
    void percentagesSortAsNumbers() {
        assertEquals(List.of("9%", "33%", "100%"), sorted("100%", "33%", "9%"));
    }

    @Test
    @DisplayName("FR-12.2 game IDs sort as numbers: 9 < 10")
    void idsSortAsNumbers() {
        assertEquals(List.of("2", "9", "10"), sorted("10", "9", "2"));
    }

    @Test
    @DisplayName("FR-12.2 dates sort by year, month, day and time, not by the day of the month")
    void datesSortByTime() {
        assertEquals(List.of("31/12/2025 23:00", "01/12/2026 10:00", "01/12/2026 11:30", "02/12/2026 09:00"),
                sorted("02/12/2026 09:00", "01/12/2026 11:30", "31/12/2025 23:00", "01/12/2026 10:00"));
    }

    @Test
    @DisplayName("FR-12.2 durations sort by length and \"-\" (no value) comes first")
    void durationsSortByLength() {
        assertEquals(List.of("-", "00:09:59", "00:10:00", "01:00:00"), sorted("01:00:00", "00:10:00", "-", "00:09:59"));
    }

    @Test
    @DisplayName("FR-12.2 names sort A to Z ignoring case")
    void namesIgnoreCase() {
        assertEquals(List.of("alice", "Bob", "carol"), sorted("carol", "Bob", "alice"));
    }

    @Test
    @DisplayName("FR-12.2 a table with the sorter sorts the Win rate column by value on a header click")
    void aTableSortsByValue() {
        DefaultTableModel model = new DefaultTableModel(new Object[][]{{"Ann", "100%"}, {"Bob", "9%"}, {"Cy", "33%"}},
                new Object[]{"Player", "Win rate"});
        JTable table = new JTable(model);
        TableSorting.install(table);
        table.getRowSorter().toggleSortOrder(1);
        List<Object> order = new ArrayList<>();
        for (int row = 0; row < table.getRowCount(); row++) {
            order.add(table.getValueAt(row, 1));
        }
        assertEquals(List.of("9%", "33%", "100%"), order);
    }
}
