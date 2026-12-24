package com.eduludo.View;

import com.eduludo.service.LearningService;
import com.eduludo.service.LearningService.Report;
import com.eduludo.service.LearningService.TopicScore;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;

/** The learning report: for each person, how well every course topic is known and what to practise next. */
public final class LearningPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JComboBox<String> player = new JComboBox<>();
    private final JLabel answered = value("answered");
    private final JLabel correct = value("correct");
    private final JLabel strongest = value("strongest");
    private final JLabel practise = value("practise");
    private final TopicChart chart = new TopicChart();
    private transient List<Report> reports = List.of();
    private boolean updating;

    public LearningPanel(Runnable onBack) {
        super(new BorderLayout(0, 14));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(22, 28, 22, 28));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = Theme.label("Learning report", Theme.HEADING, Theme.TEXT);
        title.setIcon(Theme.assetIcon("stats", 28, Theme.PRIMARY));
        top.add(title, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(Theme.label("Player:", Theme.BODY, Theme.MUTED));
        player.setName("learningPlayer");
        player.setPreferredSize(new Dimension(200, 30));
        player.addActionListener(e -> {
            if (!updating) {
                showSelected();
            }
        });
        right.add(player);
        top.add(right, BorderLayout.EAST);

        JPanel headline = new JPanel(new GridLayout(1, 4, 12, 0));
        headline.setOpaque(false);
        headline.add(card("Questions answered", answered));
        headline.add(card("Correct", correct));
        headline.add(card("Strongest topic", strongest));
        headline.add(card("Practise next", practise));
        JPanel north = new JPanel(new BorderLayout(0, 14));
        north.setOpaque(false);
        north.add(top, BorderLayout.NORTH);
        north.add(headline, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);
        add(chart, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        RoundButton back = RoundButton.secondary("Back");
        back.setThemeIcon("back", 24);
        back.addActionListener(e -> onBack.run());
        bottom.add(ThemeToggle.forFooter(), BorderLayout.WEST);
        bottom.add(back, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);
        setReports(List.of());
    }

    /** Shows fresh reports; the chosen player stays chosen if there is still a report. */
    public void setReports(List<Report> fresh) {
        Object before = player.getSelectedItem();
        reports = List.copyOf(fresh);
        updating = true;
        player.removeAllItems();
        for (Report r : reports) {
            player.addItem(r.player());
        }
        player.setSelectedItem(before);
        if (player.getSelectedIndex() < 0 && !reports.isEmpty()) {
            player.setSelectedIndex(0);
        }
        player.setEnabled(!reports.isEmpty());
        updating = false;
        showSelected();
    }

    private void showSelected() {
        int i = player.getSelectedIndex();
        Report r = i < 0 || i >= reports.size() ? null : reports.get(i);
        answered.setText(r == null ? "0" : String.valueOf(r.answered()));
        correct.setText(r == null ? "-" : r.percent() + "%");
        strongest.setText(r == null ? "-" : r.strongest().map(t -> t.topic().displayName()).orElse("-"));
        practise.setText(r == null ? "-" : r.practiseNext().map(t -> t.topic().displayName()).orElse("-"));
        strongest.setToolTipText(strongest.getText());
        practise.setToolTipText(practise.getText());
        chart.setTopics(r == null ? List.of() : r.topics());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Theme.paintTabletop(g, this);
        g.dispose();
    }

    private static JLabel value(String name) {
        JLabel label = Theme.label("-", Theme.SUBHEADING.deriveFont(18f), Theme.TEXT);
        label.setName(name);
        return label;
    }

    private static JPanel card(String caption, JLabel value) {
        Theme.CardPanel card = new Theme.CardPanel(new BorderLayout(0, 4));
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));
        card.add(Theme.label(caption, Theme.SMALL, Theme.MUTED), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    /** One bar per course topic, with the score and the verdict written out (colour is never the only cue). */
    private static final class TopicChart extends JComponent {
        private static final long serialVersionUID = 1L;
        private transient List<TopicScore> topics = List.of();

        void setTopics(List<TopicScore> topics) {
            this.topics = topics;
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
            g.setFont(Theme.SUBHEADING);
            g.setColor(Theme.TEXT);
            g.drawString("Correct answers per course topic", 22, 34);
            g.setFont(Theme.BODY);
            if (topics.isEmpty()) {
                g.setColor(Theme.MUTED);
                g.drawString("No questions answered yet. Play a Medium or Hard game and land on the ? squares.", 22, 66);
                g.dispose();
                return;
            }
            FontMetrics fm = g.getFontMetrics();
            int label = 200;
            int result = 230;
            int bar = Math.max(40, w - 44 - label - result);
            int row = Math.min(54, (h - 86) / topics.size());
            for (int i = 0; i < topics.size(); i++) {
                TopicScore t = topics.get(i);
                int y = 56 + i * row;
                int text = y + row / 2 + fm.getAscent() / 2 - 2;
                g.setColor(Theme.TEXT);
                g.drawString(t.topic().displayName(), 22, text);
                g.setColor(Theme.PROGRESS_TRACK);
                g.fillRoundRect(22 + label, y + row / 2 - 9, bar, 18, 12, 12);
                g.setColor(color(t.verdict()));
                if (t.correct() > 0) {
                    g.fillRoundRect(22 + label, y + row / 2 - 9, Math.max(12, bar * t.percent() / 100), 18, 12, 12);
                }
                g.setColor(Theme.TEXT);
                g.drawString(t.correct() + " of " + t.answered() + "   " + t.verdict().text(), 36 + label + bar, text);
            }
            g.setFont(Theme.SMALL);
            g.setColor(Theme.MUTED);
            g.drawString("A topic is judged after " + LearningService.MIN_ANSWERS + " answers.", 22, h - 14);
            g.dispose();
        }

        private static Color color(LearningService.Verdict verdict) {
            return switch (verdict) {
                case STRONG -> Theme.SUCCESS;
                case GETTING_THERE -> Theme.ACCENT_GOLD;
                case PRACTISE -> Theme.DANGER;
                case TOO_FEW -> Theme.MUTED;
            };
        }
    }
}
