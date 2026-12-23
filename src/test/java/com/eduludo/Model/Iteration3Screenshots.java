package com.eduludo.Model;

import com.eduludo.Model.ai.AiLevel;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.GamePanel;
import com.eduludo.View.HistoryPanel;
import com.eduludo.View.SetupPanel;
import com.eduludo.persistence.QuestionJson;

import javax.imageio.ImageIO;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Screenshots of the Iteration 3 screens for the system report, drawn from the real Swing panels (works without a
 * display). Run after the build: {@code java -cp build/classes;build/test-classes;lib/sqlite-jdbc-3.55.0.0.jar
 * com.eduludo.Model.Iteration3Screenshots docs/iteration3/img}.
 */
public final class Iteration3Screenshots {

    private static File out;

    private Iteration3Screenshots() {
    }

    public static void main(String[] args) throws Exception {
        out = new File(args[0]);
        out.mkdirs();
        SwingUtilities.invokeAndWait(Iteration3Screenshots::setup);
        SwingUtilities.invokeAndWait(Iteration3Screenshots::history);
        SwingUtilities.invokeAndWait(Iteration3Screenshots::admin);
        board();
        dialog("saves-list", () -> com.eduludo.View.Dialogs.chooseSave(null, List.of(
                "14/12/2026 18:40  -  Hard game of Dana, Computer-Green, Omar, played for 00:12:31",
                "13/12/2026 20:05  -  Medium game of Kasem, Ahmad, played for 00:07:02",
                "12/12/2026 17:15  -  Cannot be loaded",
                "11/12/2026 16:30  -  Easy game of Omar, Computer-Blue, played for 00:03:48"),
                List.of(true, true, false, true)));
        dialog("history-retry", () -> com.eduludo.View.Dialogs.retryHistory(null,
                "history.csv is open in another program (Excel)."));
        com.eduludo.service.ProfileService profiles = new com.eduludo.service.ProfileService(
                com.eduludo.persistence.ProfileRepository.inMemory());
        profiles.create("Dana", com.eduludo.Model.PlayerColor.GREEN);
        profiles.create("Omar", com.eduludo.Model.PlayerColor.BLUE);
        profiles.create("Kasem", com.eduludo.Model.PlayerColor.YELLOW);
        dialog("profiles", () -> com.eduludo.View.ProfilesPanel.showDialog(null,
                new com.eduludo.View.ProfilesPanel.Actions() {
                    @Override
                    public List<com.eduludo.Model.Profile> profiles() {
                        return profiles.list();
                    }

                    @Override
                    public String create(String name, com.eduludo.Model.PlayerColor colour) {
                        return null;
                    }

                    @Override
                    public String changeColour(String name, com.eduludo.Model.PlayerColor colour) {
                        return null;
                    }

                    @Override
                    public String delete(String name) {
                        return null;
                    }
                }));
        GameRecord done = new GameRecord("5", LocalDateTime.of(2026, 12, 18, 19, 30), Difficulty.MEDIUM, 1475, List.of(
                new GameRecord.RankedPlayer(1, "Dana", com.eduludo.Model.PlayerColor.RED, false),
                new GameRecord.RankedPlayer(2, "Computer-Green", com.eduludo.Model.PlayerColor.GREEN, true),
                new GameRecord.RankedPlayer(3, "Omar", com.eduludo.Model.PlayerColor.BLUE, false)));
        dialog("results-kept-for-later", () -> com.eduludo.View.Dialogs.gameOver(null, done,
                "Not saved yet: kept for later (history_pending.csv)"));
        System.exit(0);
    }

    private static void setup() {
        SetupPanel panel = new SetupPanel(new SetupPanel.Actions() {
            @Override
            public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
            }

            @Override
            public void back() {
            }
        });
        List<JTextField> names = find(panel, JTextField.class);
        names.get(0).setText("Dana");
        names.get(1).setText("Omar");
        List<JCheckBox> ai = find(panel, JCheckBox.class).stream().filter(c -> "AI".equals(c.getText())).toList();
        ai.get(2).doClick();
        ai.get(3).doClick();
        find(panel, JComboBox.class).stream().filter(c -> "aiLevel".equals(c.getName())).findFirst().orElseThrow()
                .setSelectedItem(AiLevel.HARD);
        saveDisplayable(panel, "setup-ai-level", 1000, 700);
    }

    private static void history() {
        HistoryPanel panel = new HistoryPanel(() -> { });
        panel.setRecords(List.of(
                record(4, LocalDateTime.of(2026, 12, 12, 18, 5), Difficulty.HARD, 1934, "Dana", "Computer-Yellow", "Omar"),
                record(3, LocalDateTime.of(2026, 12, 11, 20, 40), Difficulty.MEDIUM, 1260, "Kasem", "Dana"),
                record(2, LocalDateTime.of(2026, 12, 10, 17, 15), Difficulty.EASY, 845, "Ahmad", "Kasem", "Omar"),
                record(1, LocalDateTime.of(2026, 12, 9, 16, 0), Difficulty.EASY, 702, "dana", "Ahmad")));
        find(panel, JTextField.class).stream().filter(c -> "playerFilter".equals(c.getName())).findFirst()
                .orElseThrow().setText("dana");
        saveDisplayable(panel, "history-name-filter", 1100, 520);
    }

    private static void admin() {
        AdminPanel panel = new AdminPanel();
        List<Question> bank = QuestionJson.fromJson(readDefaults());
        panel.setQuestions(bank);
        find(panel, JComboBox.class).stream().filter(c -> "topicFilter".equals(c.getName())).findFirst()
                .orElseThrow().setSelectedItem("Design Patterns");
        saveDisplayable(panel, "admin-topic-filter", 1100, 520);
    }

    private static void board() throws Exception {
        GamePanel[] holder = new GamePanel[1];
        Game[] game = new Game[1];
        SwingUtilities.invokeAndWait(() -> {
            List<Question> bank = QuestionJson.fromJson(readDefaults());
            Game g = Game.builder().difficulty(Difficulty.HARD).random(new Random(3)).aiLevel(AiLevel.HARD)
                    .questions(level -> bank.stream().filter(q -> q.level() == level).findFirst().orElseThrow())
                    .addPlayer("Dana", PlayerColor.RED, false).addPlayer("Computer-Green", PlayerColor.GREEN, true)
                    .addPlayer("Omar", PlayerColor.YELLOW, false).addPlayer("Computer-Blue", PlayerColor.BLUE, true)
                    .build();
            GamePanel panel = new GamePanel();
            panel.bind(g, new GamePanel.Actions() {
                public void roll() { }
                public void pieceClicked(Piece p) { }
                public void quit() { }
                public void showRules() { }
            });
            g.addListener((x, event) -> panel.log(event));
            g.start();
            ComputerPlayer ai = new ComputerPlayer(new Random(4), AiLevel.HARD);
            for (int i = 0; i < 160 && !g.isOver(); i++) {
                switch (g.phase()) {
                    case WAITING_FOR_ROLL -> g.roll();
                    case CHOOSING_MOVE -> g.choose(ai.chooseMove(g));
                    case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
                    case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
                    default -> { }
                }
            }
            while (g.phase() != Phase.WAITING_FOR_ROLL && !g.isOver()) {
                switch (g.phase()) {
                    case CHOOSING_MOVE -> g.choose(ai.chooseMove(g));
                    case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
                    case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
                    default -> { }
                }
            }
            panel.setSize(1366, 768);
            layout(panel);
            panel.refresh();
            holder[0] = panel;
            game[0] = g;
        });
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
            boolean[] animating = {false};
            SwingUtilities.invokeAndWait(() -> animating[0] = holder[0].isAnimating());
            if (!animating[0]) {
                break;
            }
        }
        Thread.sleep(300);
        SwingUtilities.invokeAndWait(() -> saveDisplayable(holder[0], "board-letters-hard", 1366, 768));
    }

    /** Opens a modal dialog, saves what it shows, then closes it. */
    private static void dialog(String name, Runnable open) throws Exception {
        Thread capture = new Thread(() -> {
            try {
                for (int i = 0; i < 50; i++) {
                    Thread.sleep(200);
                    java.awt.Window[] shown = {null};
                    SwingUtilities.invokeAndWait(() -> {
                        for (java.awt.Window w : java.awt.Window.getWindows()) {
                            if (w instanceof javax.swing.JDialog && w.isShowing()) {
                                shown[0] = w;
                            }
                        }
                    });
                    if (shown[0] != null) {
                        Thread.sleep(400);
                        SwingUtilities.invokeAndWait(() -> {
                            javax.swing.JDialog d = (javax.swing.JDialog) shown[0];
                            java.awt.Container c = d.getContentPane();
                            BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(),
                                    BufferedImage.TYPE_INT_RGB);
                            Graphics2D g = image.createGraphics();
                            c.printAll(g);
                            g.dispose();
                            try {
                                ImageIO.write(image, "png", new File(out, name + ".png"));
                            } catch (java.io.IOException e) {
                                throw new java.io.UncheckedIOException(e);
                            }
                            System.out.println("saved " + name);
                            d.dispose();
                        });
                        return;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        capture.start();
        SwingUtilities.invokeAndWait(open);
        capture.join();
    }

    private static GameRecord record(int id, LocalDateTime when, Difficulty d, long seconds, String... names) {
        List<GameRecord.RankedPlayer> ranking = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            ranking.add(new GameRecord.RankedPlayer(i + 1, names[i], null, names[i].startsWith("Computer-")));
        }
        return new GameRecord(Integer.toString(id), when, d, seconds, ranking);
    }

    private static String readDefaults() {
        try (var in = Iteration3Screenshots.class.getResourceAsStream("/com/eduludo/questions-default.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> List<T> find(Component c, Class<T> type) {
        List<T> found = new ArrayList<>();
        if (type.isInstance(c)) {
            found.add(type.cast(c));
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                found.addAll(find(child, type));
            }
        }
        return found;
    }

    private static void saveDisplayable(JPanel panel, String name, int w, int h) {
        JFrame frame = new JFrame();
        frame.setContentPane(panel);
        frame.addNotify();
        try {
            panel.setSize(w, h);
            layout(panel);
            BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            panel.printAll(g);
            g.dispose();
            ImageIO.write(image, "png", new File(out, name + ".png"));
            System.out.println("saved " + name);
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            frame.dispose();
        }
    }

    private static void layout(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container container) {
                layout(container);
            }
        }
    }
}
