package com.eduludo.View;

import javax.swing.JTable;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Header-click sorting by value (SRS FR-12.2): numbers, percentages ("9%" before "33%"), durations (HH:MM:SS),
 * dates (dd/MM/yyyy HH:mm) and IDs sort as values, not as text. "-" (no value) sorts first; text ignores case.
 */
public final class TableSorting {

    private static final Pattern NUMBER = Pattern.compile("#?(-?\\d+(?:\\.\\d+)?)\\s*%?");
    private static final Pattern DURATION = Pattern.compile("(\\d+):(\\d{2}):(\\d{2})");
    private static final Pattern DATE = Pattern.compile("(\\d{2})/(\\d{2})/(\\d{4})(?:[ ;](\\d{2}):(\\d{2})(?::(\\d{2}))?)?");

    /** Compares two cell values as described above. */
    public static final Comparator<Object> BY_VALUE = (a, b) -> {
        Double x = numeric(a);
        Double y = numeric(b);
        if (x != null && y != null) {
            return Double.compare(x, y);
        }
        if (x != null || y != null) {
            return x != null ? -1 : 1; // values before free text
        }
        return String.valueOf(a).compareToIgnoreCase(String.valueOf(b));
    };

    private TableSorting() {
    }

    /** Installs a row sorter that uses {@link #BY_VALUE} for every column. */
    public static void install(JTable table) {
        TableRowSorter<TableModel> sorter = new TableRowSorter<>(table.getModel());
        for (int c = 0; c < table.getModel().getColumnCount(); c++) {
            sorter.setComparator(c, BY_VALUE);
        }
        table.setRowSorter(sorter);
    }

    /** The value of a cell as a number, or null for free text. "-" and empty cells are the smallest value. */
    static Double numeric(Object value) {
        if (value == null) {
            return Double.NEGATIVE_INFINITY;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        String s = value.toString().strip();
        if (s.isEmpty() || s.equals("-")) {
            return Double.NEGATIVE_INFINITY;
        }
        Matcher m = NUMBER.matcher(s);
        if (m.matches()) {
            return Double.parseDouble(m.group(1));
        }
        m = DURATION.matcher(s);
        if (m.matches()) {
            return Double.parseDouble(m.group(1)) * 3600 + Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3));
        }
        m = DATE.matcher(s);
        if (m.matches()) {
            long key = Long.parseLong(m.group(3)) * 10_000 + Long.parseLong(m.group(2)) * 100 + Long.parseLong(m.group(1));
            key = key * 10_000 + (m.group(4) == null ? 0 : Long.parseLong(m.group(4)) * 100 + Long.parseLong(m.group(5)));
            key = key * 100 + (m.group(6) == null ? 0 : Long.parseLong(m.group(6)));
            return (double) key;
        }
        return null;
    }
}
