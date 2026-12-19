package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Game history: date, level, duration, winner and full ranking of every finished game, with a level filter. */
public final class HistoryPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final transient List<GameRecord> all = new ArrayList<>();
    private final Model model = new Model();
    private final JComboBox<String> filter = new JComboBox<>(new String[] {"All levels", "Easy", "Medium", "Hard"});
    /** SRS FR-8.5: only games in which a player with this text in the name took part. */
    private final JTextField playerFilter = new JTextField(12);
    private final JLabel summary = Theme.label(" ", Theme.BODY, Theme.MUTED);

    public HistoryPanel(Runnable back) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = Theme.label("Game history", Theme.HEADING, Theme.TEXT);
        title.setIcon(Theme.assetIcon("history", 28, Theme.PRIMARY));
        top.add(title, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(Theme.label("Show:", Theme.BODY, Theme.MUTED));
        filter.addActionListener(e -> apply());
        right.add(filter);
        right.add(Theme.label("Player:", Theme.BODY, Theme.MUTED));
        playerFilter.setName("playerFilter");
        playerFilter.setToolTipText("Show only games of players whose name contains this text");
        playerFilter.setBackground(Theme.PANEL);
        playerFilter.setForeground(Theme.TEXT);
        playerFilter.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        playerFilter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                apply();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                apply();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                apply();
            }
        });
        right.add(playerFilter);
        top.add(right, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JTable table = new JTable(model);
        table.setRowHeight(28);
        table.setFont(Theme.BODY);
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.PANEL);
        table.setGridColor(Theme.BORDER);
        table.setSelectionBackground(Theme.SECONDARY_BUTTON);
        table.setSelectionForeground(Theme.TEXT);
        table.setShowVerticalLines(false);
        table.getTableHeader().setFont(Theme.BODY_BOLD);
        table.getTableHeader().setBackground(Theme.PRIMARY);
        table.getTableHeader().setForeground(Theme.readableText(Theme.PRIMARY, Theme.WHITE));
        table.getTableHeader().setOpaque(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        TableSorting.install(table); // header click sorts numbers, dates and durations by value
        table.getColumnModel().getColumn(0).setPreferredWidth(130);
        table.getColumnModel().getColumn(1).setPreferredWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(70);
        table.getColumnModel().getColumn(3).setPreferredWidth(120);
        table.getColumnModel().getColumn(4).setPreferredWidth(420);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader()); // also before the window is shown (screenshots)
        scroll.setBackground(Theme.PANEL);
        scroll.getViewport().setBackground(Theme.PANEL);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1));
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(summary, BorderLayout.CENTER);
        RoundButton backButton = RoundButton.secondary("Back");
        backButton.setIcon(Theme.assetIcon("back"));
        backButton.addActionListener(e -> back.run());
        bottom.add(ThemeToggle.forFooter(), BorderLayout.WEST);
        bottom.add(backButton, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);
    }

    @Override
    protected void paintComponent(java.awt.Graphics graphics) {
        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
        Theme.paintTabletop(g, this);
        g.dispose();
    }

    public void setRecords(List<GameRecord> records) {
        all.clear();
        all.addAll(records);
        apply();
    }

    private void apply() {
        int sel = filter.getSelectedIndex();
        String name = playerFilter.getText().strip().toLowerCase(java.util.Locale.ROOT);
        List<GameRecord> shown = all.stream()
                .filter(r -> sel == 0 || r.difficulty() == Difficulty.values()[sel - 1])
                .filter(r -> name.isEmpty() || r.ranking().stream()
                        .anyMatch(p -> p.name().toLowerCase(java.util.Locale.ROOT).contains(name)))
                .toList();
        model.rows = new ArrayList<>(shown);
        model.fireTableDataChanged();
        if (shown.isEmpty()) {
            summary.setText(all.isEmpty() ? "No games played yet." : "No games match this filter.");
        } else {
            long avg = (long) shown.stream().mapToLong(GameRecord::durationSeconds).average().orElse(0);
            summary.setText(shown.size() + " game(s)    Average time: " + GameRecord.formatSeconds(avg));
        }
    }

    private static final class Model extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        /** SRS FR-8.5: gameID, difficulty, date and time, places and duration. */
        private static final String[] COLUMNS = {"Game ID", "Date", "Level", "Time", "Winner", "Ranking"};
        private transient List<GameRecord> rows = new ArrayList<>();

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int col) {
            GameRecord r = rows.get(row);
            return switch (col) {
                case 0 -> r.id();
                case 1 -> r.startedAt().format(FMT);
                case 2 -> r.difficulty().displayName();
                case 3 -> r.formattedDuration();
                case 4 -> r.winnerName();
                default -> r.ranking().stream()
                        .map(p -> p.place() + ". " + p.name()
                                + (p.color() == null ? "" : " (" + p.color().displayName()
                                + (p.computer() ? ", computer" : "") + ")"))
                        .collect(Collectors.joining("   "));
            };
        }
    }
}
