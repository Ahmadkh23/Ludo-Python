package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.persistence.AnswerRepository;
import com.eduludo.persistence.EncryptedQuestionRepository;
import com.eduludo.persistence.QuestionJson;
import com.eduludo.service.ExplanationBook;
import com.eduludo.service.LearningService;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;

/** Opens the real dialogs of the bonus features, uses them like a player and saves pictures of them. */
public final class BonusCheck {

    private static final File OUT = new File(System.getProperty("eduludo.ui.out", "build/ui"));
    private static int failures;

    private BonusCheck() {
    }

    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("Bonus checks skipped: no display.");
            return;
        }
        Sounds.muteThisRun(); // the build stays quiet
        run();
        System.out.println(failures == 0 ? "All bonus feature checks passed." : failures + " bonus check(s) FAILED.");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void run() throws Exception {
        List<Question> bank = QuestionJson.fromJson(EncryptedQuestionRepository.readDefaultResource());
        ExplanationBook book = ExplanationBook.bundled();
        // the question with the longest answers is the hardest one to fit
        Question longest = bank.stream().max((a, b) -> Integer.compare(String.join("", a.options()).length(),
                String.join("", b.options()).length())).orElseThrow();
        int[] result = new int[1];
        SwingUtilities.invokeAndWait(() -> {
            after(500, d -> {
                button(d, "answerA").doClick();
                button(d, "fiftyFifty").doClick();
                require(!button(d, "answerA").isEnabled() && !button(d, "submit").isEnabled(),
                        "50:50 removes two answers, also a selected one");
                require(!button(d, "fiftyFifty").isEnabled(), "the 50:50 can be used only once");
                shot("bonus-fifty-fifty", d);
                button(d, "answer" + "ABCD".charAt(longest.correctIndex())).doClick();
                button(d, "submit").doClick();
                require(BonusViewTest.find(d.getContentPane(), JTextArea.class, "explanation").isVisible(),
                        "the explanation appears after the answer");
            });
            after(1100, d -> {
                JTextArea why = BonusViewTest.find(d.getContentPane(), JTextArea.class, "explanation");
                require(why.getHeight() >= why.getPreferredSize().height, "the whole explanation is readable");
                shot("bonus-explanation", d);
                button(d, "continue").doClick();
            });
            int c = longest.correctIndex();
            List<Integer> gone = c == 0 ? List.of(1, 2) : List.of(0, c == 1 ? 2 : 1);
            result[0] = QuestionDialog.ask(null, longest, "Dana", PlayerColor.RED, right -> 3,
                    new QuestionDialog.Extras(30, () -> gone, book.explain(longest).orElse(null)));
        });
        require(result[0] == longest.correctIndex(), "the submitted answer is returned");

        Question first = bank.get(0);
        SwingUtilities.invokeAndWait(() -> {
            after(1700, d -> {
                require(button(d, "continue").isVisible(), "when the time is up the question is closed for answers");
                shot("bonus-time-up", d);
                button(d, "continue").doClick();
            });
            result[0] = QuestionDialog.ask(null, first, "Dana", PlayerColor.RED, right -> 1,
                    new QuestionDialog.Extras(1, null, book.explain(first).orElse(null)));
        });
        require(!first.isCorrect(result[0]), "no answer in time counts as wrong");

        GameRecord record = new GameRecord("bonus", LocalDateTime.of(2026, 12, 23, 18, 0), Difficulty.HARD, 1500, List.of(
                new GameRecord.RankedPlayer(1, "Dana", PlayerColor.GREEN, false),
                new GameRecord.RankedPlayer(2, "Omar", PlayerColor.RED, false),
                new GameRecord.RankedPlayer(3, "Kasem", PlayerColor.BLUE, false),
                new GameRecord.RankedPlayer(4, "Computer-Yellow", PlayerColor.YELLOW, true)));
        boolean[] again = new boolean[1];
        SwingUtilities.invokeAndWait(() -> {
            after(2500, d -> {
                shot("bonus-results", d);
                AbstractButton b = BonusViewTest.find(d.getContentPane(), AbstractButton.class, "Play again");
                java.awt.Point p = SwingUtilities.convertPoint(b, b.getWidth() / 2, b.getHeight() / 2, d.getLayeredPane());
                require(!d.getGlassPane().contains(p), "the confetti does not catch the clicks on the buttons");
                b.doClick();
            });
            again[0] = Dialogs.gameOver(null, record);
        });
        require(again[0], "Play again works on the results screen");

        LearningService learning = new LearningService(AnswerRepository.inMemory());
        int[][] marks = {{5, 6}, {2, 5}, {3, 5}, {4, 4}, {1, 5}, {1, 2}};
        String[] topics = {"Scrum", "Requirements validation", "Software reviews", "MVC", "Boundary value analysis",
            "Refactoring"};
        for (int t = 0; t < topics.length; t++) {
            for (int i = 0; i < marks[t][1]; i++) {
                learning.record("Dana", new Question(1, QuestionLevel.EASY, topics[t], "Q", List.of("a", "b", "c", "d"), 0),
                        i < marks[t][0]);
            }
        }
        SwingUtilities.invokeAndWait(() -> {
            LearningPanel panel = new LearningPanel(() -> { });
            panel.setReports(learning.reports());
            screen("bonus-learning-report", panel, 1100, 700);
        });
    }

    /** Runs an action on the open dialog after a delay; a failure closes the dialog, so the check never hangs. */
    private static void after(int ms, Consumer<JDialog> action) {
        Timer t = new Timer(ms, e -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing()) {
                    try {
                        action.accept(d);
                    } catch (RuntimeException problem) {
                        problem.printStackTrace(System.out);
                        require(false, "the dialog works: " + problem);
                        d.dispose();
                    }
                }
            }
        });
        t.setRepeats(false);
        t.start();
    }

    private static AbstractButton button(JDialog d, String name) {
        return BonusViewTest.find(d.getContentPane(), AbstractButton.class, name);
    }

    private static void require(boolean ok, String what) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) {
            failures++;
        }
    }

    private static void shot(String name, JDialog d) {
        save(name, d.getRootPane(), d.getRootPane().getWidth(), d.getRootPane().getHeight());
    }

    /** For the play check, which lives in another package. */
    public static void quiet() {
        Sounds.muteThisRun();
    }

    static void screen(String name, JPanel panel, int width, int height) {
        javax.swing.JFrame frame = new javax.swing.JFrame();
        frame.setUndecorated(true);
        frame.setContentPane(panel);
        frame.setSize(width, height);
        frame.addNotify();
        frame.validate();
        save(name, panel, width, height);
        frame.dispose();
    }

    private static void save(String name, Component c, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        c.paint(g);
        g.dispose();
        try {
            OUT.mkdirs();
            ImageIO.write(image, "png", new File(OUT, name + ".png"));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
