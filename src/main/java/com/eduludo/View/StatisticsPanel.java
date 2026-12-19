package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.service.stats.PlayerStandingsReport;
import com.eduludo.service.stats.StatisticsService;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * Statistics screen: headline numbers, then one table per report (players, levels, months) and a chart of the
 * wins per player. Every table gets its data through a {@link ReportTableAdapter}. The level filter is passed to
 * the controller, which recomputes the statistics.
 */
public final class StatisticsPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String[] LEVELS = {"All levels", "Easy", "Medium", "Hard"};

    /** Implemented by the AppController. */
    public interface Actions {
        void levelChanged(Difficulty level);

        void back();
    }

    private final JComboBox<String> filter = new JComboBox<>(LEVELS);
    private final JLabel games = value();
    private final JLabel totalTime = value();
    private final JLabel topPlayer = value();
    private final JLabel fastestWin = value();
    private final JLabel description = Theme.label(" ", Theme.BODY, Theme.MUTED);
    private final CardLayout cards = new CardLayout();
    private final JPanel cardHolder = new JPanel(cards);
    private final JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final WinsChart chart = new WinsChart();
    private final transient List<RoundButton> tabButtons = new ArrayList<>();
    private final transient List<String> descriptions = new ArrayList<>();
    private int selectedTab;
    private boolean updating;

    public StatisticsPanel(Actions actions) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = Theme.label("Statistics", Theme.HEADING, Theme.TEXT);
        title.setIcon(Theme.assetIcon("stats", 28, Theme.PRIMARY));
        top.add(title, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(Theme.label("Show:", Theme.BODY, Theme.MUTED));
        filter.addActionListener(e -> {
            if (!updating) {
                int sel = filter.getSelectedIndex();
                actions.levelChanged(sel == 0 ? null : Difficulty.values()[sel - 1]);
            }
        });
        right.add(filter);
        top.add(right, BorderLayout.EAST);

        JPanel headline = new JPanel(new GridLayout(1, 4, 12, 0));
        headline.setOpaque(false);
        headline.add(card("Games played", games));
        headline.add(card("Total play time", totalTime));
        headline.add(card("Most wins", topPlayer));
        headline.add(card("Fastest game", fastestWin));

        JPanel north = new JPanel(new BorderLayout(0, 14));
        north.setOpaque(false);
        north.add(top, BorderLayout.NORTH);
        north.add(headline, BorderLayout.CENTER);
        tabs.setOpaque(false);
        JPanel tabRow = new JPanel(new BorderLayout(12, 0));
        tabRow.setOpaque(false);
        tabRow.add(tabs, BorderLayout.WEST);
        tabRow.add(description, BorderLayout.CENTER);
        north.add(tabRow, BorderLayout.SOUTH);
        add(north, BorderLayout.NORTH);

        cardHolder.setOpaque(false);
        add(cardHolder, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        RoundButton backButton = RoundButton.secondary("Back");
        backButton.setIcon(Theme.assetIcon("back"));
        backButton.addActionListener(e -> actions.back());
        bottom.add(ThemeToggle.forFooter(), BorderLayout.WEST);
        bottom.add(backButton, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);
    }

    /**
     * Shows freshly computed statistics.
     *
     * @param level     the level they were computed for ({@code null} = all), shown in the filter
     * @param tables    one adapted report per tab
     * @param standings the player standings, for the wins chart
     */
    public void show(Difficulty level, StatisticsService.Overview overview, List<ReportTableAdapter<?>> tables,
                     List<PlayerStandingsReport.Row> standings) {
        updating = true;
        filter.setSelectedIndex(level == null ? 0 : level.ordinal() + 1);
        updating = false;
        games.setText(String.valueOf(overview.games()));
        totalTime.setText(GameRecord.formatSeconds(overview.totalSeconds()));
        topPlayer.setText(overview.topPlayer());
        fastestWin.setText(overview.fastestWin());

        cardHolder.removeAll();
        tabs.removeAll();
        tabButtons.clear();
        descriptions.clear();
        for (int i = 0; i < tables.size(); i++) {
            ReportTableAdapter<?> adapter = tables.get(i);
            JComponent content = scroll(table(adapter));
            if (overview.games() == 0) {
                // SRS FR-12.2: with no data the screen says so instead of showing empty tables.
                JPanel empty = new JPanel(new BorderLayout(0, 8));
                empty.setOpaque(false);
                JLabel note = Theme.label("No games played yet", Theme.BODY_BOLD, Theme.MUTED);
                note.setName("noGames");
                empty.add(note, BorderLayout.NORTH);
                empty.add(content, BorderLayout.CENTER);
                content = empty;
            }
            if (i == 0) {
                JPanel withChart = new JPanel(new BorderLayout(12, 0));
                withChart.setOpaque(false);
                withChart.add(content, BorderLayout.CENTER);
                chart.setRows(standings);
                withChart.add(chart, BorderLayout.EAST);
                content = withChart;
            }
            cardHolder.add(content, String.valueOf(i));
            int index = i;
            RoundButton tab = RoundButton.secondary(adapter.report().title());
            tab.addActionListener(e -> select(index));
            tabButtons.add(tab);
            descriptions.add(adapter.report().description());
            tabs.add(tab);
        }
        select(Math.min(selectedTab, Math.max(0, tables.size() - 1)));
        revalidate();
        repaint();
    }

    private void select(int index) {
        selectedTab = index;
        cards.show(cardHolder, String.valueOf(index));
        for (int i = 0; i < tabButtons.size(); i++) {
            RoundButton b = tabButtons.get(i);
            b.setBase(i == index ? Theme.PRIMARY : Theme.SECONDARY_BUTTON);
            b.setTextColor(i == index ? Theme.WHITE : Theme.TEXT);
        }
        description.setText(index < descriptions.size() ? descriptions.get(index) : " ");
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Theme.paintTabletop(g, this);
        g.dispose();
    }

    // ------------------------------------------------------------------ building blocks

    private static JLabel value() {
        return Theme.label("-", Theme.SUBHEADING.deriveFont(20f), Theme.TEXT);
    }

    private static JPanel card(String caption, JLabel value) {
        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 4));
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));
        card.add(Theme.label(caption, Theme.SMALL, Theme.MUTED), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private static JTable table(ReportTableAdapter<?> adapter) {
        JTable table = new JTable(adapter);
        table.setName("reportTable");
        // SRS FR-12.2: every column can be sorted by clicking its header (numbers sort as numbers).
        TableSorting.install(table); // header click sorts numbers, dates and durations by value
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
        table.getTableHeader().setReorderingAllowed(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // Numbers are centred so the columns read as a scoreboard.
        DefaultTableCellRenderer centered = new DefaultTableCellRenderer();
        centered.setHorizontalAlignment(SwingConstants.CENTER);
        table.setDefaultRenderer(Integer.class, centered);
        table.setDefaultRenderer(Double.class, centered);
        return table;
    }

    private static JScrollPane scroll(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        // Attach the header now, not only when the window is shown, so screenshots and checks see it too.
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setBackground(Theme.PANEL);
        scroll.getViewport().setBackground(Theme.PANEL);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1));
        return scroll;
    }

    /** A small bar chart of the wins of the best players. */
    private static final class WinsChart extends JComponent {
        private static final long serialVersionUID = 1L;
        private static final int MAX_BARS = 6;
        private transient List<PlayerStandingsReport.Row> rows = List.of();

        WinsChart() {
            setPreferredSize(new Dimension(300, 200));
        }

        void setRows(List<PlayerStandingsReport.Row> rows) {
            this.rows = rows.stream().filter(r -> r.wins() > 0).limit(MAX_BARS).toList();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g.setColor(Theme.PANEL);
            g.fillRoundRect(0, 0, w - 1, h - 1, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
            g.setColor(Theme.BORDER);
            g.drawRoundRect(0, 0, w - 1, h - 1, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
            g.setFont(Theme.BODY_BOLD);
            g.setColor(Theme.TEXT);
            g.drawString("Wins per player", 16, 28);
            if (rows.isEmpty()) {
                g.setFont(Theme.BODY);
                g.setColor(Theme.MUTED);
                g.drawString("No wins on this level yet.", 16, 56);
                g.dispose();
                return;
            }
            int max = rows.stream().mapToInt(PlayerStandingsReport.Row::wins).max().orElse(1);
            Font font = Theme.BODY;
            g.setFont(font);
            FontMetrics fm = g.getFontMetrics();
            int labelWidth = 92;
            int top = 46;
            int rowHeight = Math.min(34, (h - top - 14) / rows.size());
            int barMax = w - 16 - labelWidth - 44;
            for (int i = 0; i < rows.size(); i++) {
                PlayerStandingsReport.Row r = rows.get(i);
                int y = top + i * rowHeight;
                String name = r.player();
                while (fm.stringWidth(name) > labelWidth - 8 && name.length() > 1) {
                    name = name.substring(0, name.length() - 1);
                }
                if (!name.equals(r.player())) {
                    name = name.substring(0, Math.max(1, name.length() - 1)) + "…";
                }
                g.setColor(Theme.TEXT);
                g.drawString(name, 16, y + rowHeight / 2 + fm.getAscent() / 2 - 2);
                int len = Math.max(6, (int) Math.round((double) barMax * r.wins() / max));
                g.setColor(i == 0 ? Theme.ACCENT_GOLD : Theme.PRIMARY);
                g.fillRoundRect(16 + labelWidth, y + 5, len, rowHeight - 10, 8, 8);
                g.setColor(Theme.MUTED);
                g.drawString(String.valueOf(r.wins()), 16 + labelWidth + len + 8, y + rowHeight / 2 + fm.getAscent() / 2 - 2);
            }
            g.dispose();
        }
    }
}
