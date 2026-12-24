package com.eduludo.View;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The start page with the moving python: no button of the old page is lost, and nothing covers anything else. */
class StartPageTest {

    private static final List<String> BUTTONS = List.of("Start a new game", "Resume saved game", "Statistics",
            "Game history", "How to play", "Learning report", "Player profiles", "Question manager", "Exit");

    private static StartPanel page(List<String> called) {
        return new StartPanel(new StartPanel.Actions() {
            @Override public void newGame() { called.add("Start a new game"); }
            @Override public void resumeGame() { called.add("Resume saved game"); }
            @Override public void statistics() { called.add("Statistics"); }
            @Override public void history() { called.add("Game history"); }
            @Override public void questionManager() { called.add("Question manager"); }
            @Override public void rules() { called.add("How to play"); }
            @Override public void exit() { called.add("Exit"); }
            @Override public void manageProfiles() { called.add("Player profiles"); }
            @Override public void learningReport() { called.add("Learning report"); }
        });
    }

    private static List<AbstractButton> buttons(Container c) {
        List<AbstractButton> found = new ArrayList<>();
        for (Component child : c.getComponents()) {
            if (child instanceof AbstractButton b) {
                found.add(b);
            } else if (child instanceof Container inner) {
                found.addAll(buttons(inner));
            }
        }
        return found;
    }

    @Test
    @DisplayName("Every button of the main menu is on the start page and does its own job")
    void everyButtonWorks() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            List<String> called = new ArrayList<>();
            StartPanel page = page(called);
            page.setSavedGame(true, "a game");
            List<AbstractButton> all = buttons(page);
            for (String name : BUTTONS) {
                all.stream().filter(b -> name.equals(b.getText())).findFirst().orElseThrow().doClick(0);
            }
            assertEquals(BUTTONS, called);
            assertEquals(1, all.stream().filter(SoundToggle.class::isInstance).count(), "sound");
            assertEquals(1, all.stream().filter(ThemeToggle.class::isInstance).count(), "dark mode");
        });
    }

    @ParameterizedTest(name = "window content {0} x {1}")
    @CsvSource({"884, 601", "1024, 640", "1264, 821", "1350, 690", "1536, 785", "1900, 700", "1920, 1010"})
    void nothingOverlapsAndEverythingIsInside(int width, int height) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StartPanel page = page(new ArrayList<>());
            page.setSize(width, height);
            layOut(page);
            List<Rectangle> areas = new ArrayList<>();
            for (AbstractButton b : buttons(page)) {
                Rectangle r = SwingUtilities.convertRectangle(b.getParent(), b.getBounds(), page);
                String name = b.getText() + " " + r;
                assertTrue(new Rectangle(width, height).contains(r), name + " is outside");
                assertTrue(r.width >= b.getPreferredSize().width || b instanceof SoundToggle, name + " is cut off");
                assertTrue(areas.stream().noneMatch(r::intersects), name + " covers another button");
                areas.add(r);
            }
            assertEquals(11, areas.size());
        });
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container inner) {
                layOut(inner);
            }
        }
    }

    @ParameterizedTest(name = "dark = {0}")
    @ValueSource(booleans = {false, true})
    void theFilmPlaysToTheEndAndRepeats(boolean dark) {
        PythonFilm film = new PythonFilm(dark);
        int[] loop = rgb(film.frame(film.loopStart()));
        int[] first = rgb(film.frame(0));
        assertTrue(difference(loop, first) > 1, "the mascot is not there yet in the first picture");
        assertEquals(dark, brightness(first) < 90, "night and day look different");
        for (int f = 1; f < film.length(); f++) {
            assertEquals(film.width(), film.frame(f).getWidth());
        }
        assertEquals(film.loopStart(), film.after(film.length() - 1));
        assertTrue(difference(rgb(film.frame(film.length() - 1)), loop) < 2, "the repeat starts without a jump");
    }

    @Test
    void withoutAWindowTheMenuIsShownAtOnce() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            StartPanel page = page(new ArrayList<>());
            assertFalse(page.isIntro());
            assertTrue(buttons(page).stream().allMatch(b -> b.getParent().isVisible()));
        });
    }

    private static int[] rgb(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static double difference(int[] a, int[] b) {
        long sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += Math.abs((a[i] >> 8 & 255) - (b[i] >> 8 & 255));
        }
        return (double) sum / a.length;
    }

    private static double brightness(int[] a) {
        long sum = 0;
        for (int p : a) {
            sum += p >> 8 & 255;
        }
        return (double) sum / a.length;
    }
}
