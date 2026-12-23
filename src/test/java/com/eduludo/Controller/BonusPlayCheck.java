package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.QuestionHelp;
import com.eduludo.Model.ai.AiLevel;
import com.eduludo.persistence.CsvHistoryRepository;
import com.eduludo.persistence.DataPaths;
import com.eduludo.persistence.SaveFolder;
import com.eduludo.persistence.SqliteAnswerRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.LearningService;
import com.eduludo.service.QuestionService;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * Plays the real program on the screen for a short time: clicks Roll, answers the questions, and reads the learning
 * report. Started by hand: java -cp ... com.eduludo.Controller.BonusPlayCheck [picture folder]
 */
public final class BonusPlayCheck {

    private static int questions;
    private static int fifties;

    private BonusPlayCheck() {
    }

    public static void main(String[] args) throws Exception {
        com.eduludo.View.BonusCheck.quiet();
        File out = new File(args.length > 0 ? args[0] : "build/ui");
        out.mkdirs();
        Path data = Files.createTempDirectory("eduludo-play");
        DataPaths paths = new DataPaths(data);
        AuthService auth = new AuthService(paths.adminCredentials());
        QuestionService bank = new QuestionService(new com.eduludo.persistence.SqliteQuestionRepository(paths.database(),
                new com.eduludo.security.CryptoBox("play-check".toCharArray()),
                com.eduludo.persistence.EncryptedQuestionRepository::readDefaultResource, null), auth, new Random());
        LearningService learning = new LearningService(new SqliteAnswerRepository(paths.learning()));
        Random dice = midGame(bank, new SaveFolder(paths.saves(), paths.savedGame()).newSlot());
        // starts with the dark mode remembered, like a player who used it last time
        boolean darkBefore = com.eduludo.View.Theme.isDarkMode();
        java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(com.eduludo.View.Theme.class);
        boolean rememberedDark = prefs.getBoolean("darkMode", darkBefore);
        prefs.putBoolean("darkMode", args.length > 1 && args[1].equals("dark"));
        AppController[] app = new AppController[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                throw new IllegalStateException(e);
            }
            app[0] = new AppController(bank, auth, new CsvHistoryRepository(paths.history()),
                    new SaveFolder(paths.saves(), paths.savedGame())).useLearning(learning);
            app[0].show();
            picture(out, "play-menu");
            app[0].newGame();
            picture(out, "play-setup");
            useDice(app[0], dice);
        });
        prefs.putBoolean("darkMode", rememberedDark);
        // plays like a very fast person: presses whatever button is waiting
        Timer player = new Timer(40, e -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing()) {
                    AbstractButton resume = button(d, "Resume");
                    if (resume != null) {
                        resume.doClick(0);
                        return;
                    }
                    AbstractButton next = button(d, "continue");
                    if (next != null && next.isVisible()) {
                        next.doClick(0);
                    } else if (button(d, "submit") != null) {
                        AbstractButton fifty = button(d, "fiftyFifty");
                        if (fifty.isVisible() && fifty.isEnabled()) {
                            fifties++;
                            fifty.doClick(0);
                        }
                        for (String a : new String[] {"answerA", "answerB", "answerC"}) {
                            if (button(d, a).isEnabled()) {
                                button(d, a).doClick(0);
                                break;
                            }
                        }
                        dialogPicture(out, d);
                        questions++;
                        button(d, "submit").doClick(0);
                    } else {
                        pressAny(d);
                    }
                    return;
                }
            }
            for (Window w : Window.getWindows()) {
                if (w instanceof JFrame f && f.isShowing()) {
                    AbstractButton roll = button(f, "Roll dice");
                    if (roll != null && roll.isEnabled()) {
                        roll.doClick(0);
                    }
                    clickPiece(f);
                }
            }
        });
        player.start();
        SwingUtilities.invokeLater(() -> app[0].resumeGame()); // the list of saved games is open until Resume is pressed
        long end = System.currentTimeMillis() + 45_000;
        while (System.currentTimeMillis() < end && questions < 1) {
            Thread.sleep(200);
        }
        Thread.sleep(1500); // lets the script press Continue and the piece move
        SwingUtilities.invokeAndWait(() -> {
            player.stop();
            picture(out, "play-game");
            app[0].learningReport();
            picture(out, "play-learning");
            app[0].history();
            picture(out, "play-history");
            app[0].statistics();
            picture(out, "play-statistics");
        });
        // the side panel must have the remembered colours (it used to stay white after a start in dark mode)
        BufferedImage game = ImageIO.read(new File(out, "play-game.png"));
        int light = 0;
        int all = 0;
        for (int y = 20; y < game.getHeight() - 20; y += 9) {
            for (int x = game.getWidth() * 2 / 3; x < game.getWidth() - 20; x += 9) {
                java.awt.Color c = new java.awt.Color(game.getRGB(x, y));
                all++;
                light += c.getRed() + c.getGreen() + c.getBlue() > 600 ? 1 : 0;
            }
        }
        boolean dark = args.length > 1 && args[1].equals("dark");
        boolean colours = !dark || light < all / 5;
        System.out.println("light share of the side panel " + 100 * light / all + "%" + (dark ? " (dark mode)" : ""));
        int kept = learning.reports().stream().mapToInt(LearningService.Report::answered).sum();
        System.out.println("questions answered " + questions + ", kept in the report " + kept + ", 50:50 used " + fifties);
        boolean ok = colours && questions > 0 && kept == questions && fifties >= 1 && fifties <= 2
                && !Files.exists(data.resolve("error.log"));
        System.out.println(ok ? "Play check passed." : "Play check FAILED.");
        System.exit(ok ? 0 : 1);
    }

    /**
     * Saves a Hard game and returns dice with which a question soon comes up: positions and dice are tried
     * without a window. Only runs in which every move is forced count, so the program on the screen plays the same.
     */
    private static Random midGame(QuestionService bank, com.eduludo.persistence.SavedGameRepository slot) {
        com.eduludo.Model.GameSnapshot best = null;
        int bestDice = 0;
        int fewest = Integer.MAX_VALUE;
        for (int seed = 0; seed < 40; seed++) {
            Game g = Game.builder().difficulty(Difficulty.HARD).aiLevel(AiLevel.HARD).questions(bank)
                    .random(new Random(seed)).questionHelp(new QuestionHelp(60, true))
                    .addPlayer("Dana", PlayerColor.RED, false).addPlayer("Omar", PlayerColor.GREEN, false).build();
            for (int i = 0; i < 20 || !g.canSave(); i++) {
                step(g);
            }
            com.eduludo.Model.GameSnapshot here = g.createSnapshot();
            for (int dice = 0; dice < 400; dice++) {
                int rolls = rollsToAQuestion(Game.restore(here, bank, new Random(dice), System::currentTimeMillis), fewest);
                if (rolls < fewest) {
                    fewest = rolls;
                    best = here;
                    bestDice = dice;
                }
            }
        }
        System.out.println("a question comes up within " + fewest + " rolls");
        slot.save(best);
        return new Random(bestDice);
    }

    private static int rollsToAQuestion(Game g, int limit) {
        for (int rolls = 0; rolls < Math.min(limit, 40) && !g.isOver();) {
            switch (g.phase()) {
                case WAITING_FOR_ROLL -> rolls++;
                case ANSWERING_QUESTION -> {
                    return rolls;
                }
                default -> {
                    if (g.phase() != com.eduludo.Model.Phase.CHOOSING_MOVE || g.options().size() > 1) {
                        return Integer.MAX_VALUE;
                    }
                }
            }
            step(g);
        }
        return Integer.MAX_VALUE;
    }

    private static void step(Game g) {
        switch (g.phase()) {
            case WAITING_FOR_ROLL -> g.roll();
            case CHOOSING_MOVE -> g.choose(g.options().get(0));
            case ANSWERING_QUESTION -> g.answer(0);
            case CHOOSING_OPPONENT -> g.chooseOpponentPiece(g.opponentCandidates().get(0));
            default -> throw new IllegalStateException("the game ended too early");
        }
    }

    /** The program throws real dice; the check replaces them once, before the saved game is opened. */
    private static void useDice(AppController app, Random dice) {
        try {
            java.lang.reflect.Field f = AppController.class.getDeclaredField("random");
            f.setAccessible(true);
            f.set(app, dice);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void clickPiece(JFrame f) {
        Component board = byClass(f, "BoardCanvas");
        if (board == null || !board.isShowing()) {
            return;
        }
        // click over the whole board; only a highlighted piece reacts
        for (int y = 10; y < board.getHeight(); y += 14) {
            for (int x = 10; x < board.getWidth(); x += 14) {
                board.dispatchEvent(new java.awt.event.MouseEvent(board, java.awt.event.MouseEvent.MOUSE_CLICKED,
                        System.currentTimeMillis(), 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
            }
        }
    }

    private static Component byClass(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (c.getClass().getSimpleName().equals(name)) {
                return c;
            }
            Component inner = c instanceof Container k ? byClass(k, name) : null;
            if (inner != null) {
                return inner;
            }
        }
        return null;
    }

    private static void pressAny(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && b.isEnabled() && b.isShowing()) {
                b.doClick(0);
                return;
            }
            if (c instanceof Container k) {
                pressAny(k);
            }
        }
    }

    private static AbstractButton button(Container root, String nameOrText) {
        for (Component c : root.getComponents()) {
            if (c instanceof AbstractButton b && (nameOrText.equals(b.getName()) || nameOrText.equals(b.getText()))) {
                return b;
            }
            AbstractButton inner = c instanceof Container k ? button(k, nameOrText) : null;
            if (inner != null) {
                return inner;
            }
        }
        return null;
    }

    private static void dialogPicture(File out, JDialog d) {
        save(new File(out, "play-question.png"), d.getRootPane());
    }

    private static void save(File file, Component c) {
        BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        c.paint(g);
        g.dispose();
        try {
            ImageIO.write(image, "png", file);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void picture(File out, String name) {
        for (Window w : Window.getWindows()) {
            if (w instanceof JFrame f && f.isShowing()) {
                f.validate();
                save(new File(out, name + ".png"), f.getContentPane());
            }
        }
    }
}
