package com.eduludo.View;

import com.eduludo.Model.CourseTopic;
import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.QuestionHelp;
import com.eduludo.Model.ai.AiLevel;
import com.eduludo.service.LearningService;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bonus features on the screens, without a display. */
class BonusViewTest {

    static <T extends Component> T find(Container root, Class<T> type, String nameOrText) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) && (nameOrText.equals(c.getName())
                    || c instanceof AbstractButton b && nameOrText.equals(b.getText()))) {
                return type.cast(c);
            }
            if (c instanceof Container inner) {
                T found = find(inner, type, nameOrText);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    void theSetupScreenPassesTheQuestionExtrasOnAndRestoresThem() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionHelp[] got = new QuestionHelp[1];
            SetupPanel panel = new SetupPanel(new SetupPanel.Actions() {
                @Override public void startGame(Difficulty d, List<Game.PlayerSpec> players) { }
                @Override public void startGame(Difficulty d, AiLevel a, QuestionHelp help, List<Game.PlayerSpec> p) {
                    got[0] = help;
                }
                @Override public void back() { }
            });
            find(panel, AbstractButton.class, "Start game").doClick();
            assertEquals(new QuestionHelp(0, true), got[0], "no time limit by default: the course rules");
            find(panel, JComboBox.class, "questionTime").setSelectedItem("60 seconds");
            find(panel, JCheckBox.class, "fiftyFifty").setSelected(false);
            find(panel, AbstractButton.class, "Start game").doClick();
            assertEquals(new QuestionHelp(60, false), got[0]);
            panel.prefillHelp(new QuestionHelp(30, true));
            find(panel, AbstractButton.class, "Start game").doClick();
            assertEquals(new QuestionHelp(30, true), got[0]);
        });
    }

    @Test
    void theLearningReportFollowsTheChosenPlayer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LearningPanel panel = new LearningPanel(() -> { });
            assertEquals("0", find(panel, JLabel.class, "answered").getText());
            panel.setReports(List.of(
                    new LearningService.Report("Ann", 3, 4, List.of(new LearningService.TopicScore(CourseTopic.TESTING, 3, 4))),
                    new LearningService.Report("Ben", 1, 4, List.of(new LearningService.TopicScore(CourseTopic.REVIEWS, 1, 4)))));
            assertEquals("75%", find(panel, JLabel.class, "correct").getText());
            assertEquals("Testing and QA", find(panel, JLabel.class, "strongest").getText());
            find(panel, JComboBox.class, "learningPlayer").setSelectedItem("Ben");
            assertEquals("25%", find(panel, JLabel.class, "correct").getText());
            assertEquals("Reviews", find(panel, JLabel.class, "practise").getText());
        });
    }

    @Test
    void theMainMenuOpensTheLearningReport() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            boolean[] opened = {false};
            StartPanel menu = new StartPanel(new StartPanel.Actions() {
                @Override public void newGame() { }
                @Override public void resumeGame() { }
                @Override public void statistics() { }
                @Override public void history() { }
                @Override public void questionManager() { }
                @Override public void rules() { }
                @Override public void exit() { }
                @Override public void learningReport() { opened[0] = true; }
            });
            find(menu, AbstractButton.class, "Learning report").doClick();
            assertTrue(opened[0]);
        });
    }

    @Test
    void theMuteButtonSwitchesEverySoundOffAndOn() throws Exception {
        boolean before = Sounds.isMuted();
        try {
            Sounds.setMuted(false);
            SwingUtilities.invokeAndWait(() -> new SoundToggle().doClick());
            assertTrue(Sounds.isMuted());
            new SpeechAudio().play("Hello", com.eduludo.Model.PlayerColor.RED).get(2, TimeUnit.SECONDS); // muted voices finish at once
            SwingUtilities.invokeAndWait(() -> new SoundToggle().doClick());
            assertFalse(Sounds.isMuted());
        } finally {
            Sounds.setMuted(before);
        }
    }

    /** Every line exists for every team, can be opened, and is even: no silence, no clipping, similar loudness. */
    @Test
    void everyTeamHasAClearRecordingOfEveryLine() throws Exception {
        java.util.Set<String> shared = java.util.Set.of("FBI, open up!", "I'm freeeeeeeeee!", "OOF!", "*whistles*", "NOOO!");
        assertEquals(239, BoardCanvas.allLines().size());
        for (com.eduludo.Model.PlayerColor team : com.eduludo.Model.PlayerColor.values()) {
            for (String line : BoardCanvas.allLines()) {
                assertClear(line, team, !shared.contains(line));
            }
        }
    }

    /** The lines of the snakes and of the big python (team null) are recorded in the same quality. */
    @Test
    void everySnakeLineHasAClearRecording() throws Exception {
        java.util.List<com.eduludo.Model.PlayerColor> speakers = new java.util.ArrayList<>(
                java.util.List.of(com.eduludo.Model.PlayerColor.values()));
        speakers.add(null);
        int lines = 0;
        for (com.eduludo.Model.PlayerColor team : speakers) {
            for (String line : SnakeLines.all(team)) {
                assertClear(line, team, true);
                lines++;
            }
        }
        assertEquals(87, lines);
    }

    private static void assertClear(String line, com.eduludo.Model.PlayerColor team, boolean own) throws Exception {
        String folder = team == null ? "python" : team.name().toLowerCase(java.util.Locale.ROOT);
        String what = folder + ": " + line;
        java.net.URL clip = SpeechAudio.recording(line, team);
        assertTrue(clip != null, "no recording of " + what);
        assertEquals(own, clip.getPath().contains("/" + folder + "/"), "own voice for " + what);
        try (var audio = SpeechAudio.open(clip)) {
            byte[] pcm = audio.readAllBytes();
            double seconds = pcm.length / 2.0 / audio.getFormat().getSampleRate();
            assertTrue(seconds > 0.25 && seconds < 5, what + " takes " + seconds + " s");
            int peak = 0;
            for (int i = 0; i < pcm.length; i += 2) {
                peak = Math.max(peak, Math.abs((short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8))));
            }
            assertTrue(peak > 5000 && peak < 32700, what + " has peak " + peak);
        }
    }

    @Test
    void everyEffectIsAudibleAndEndsSilently() {
        for (Sounds.Effect e : Sounds.Effect.values()) {
            byte[] pcm = Sounds.render(e);
            int loudest = 0;
            for (int i = 0; i < pcm.length; i += 2) {
                loudest = Math.max(loudest, Math.abs((short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8))));
            }
            assertTrue(loudest > 3000, e + " is too quiet: " + loudest);
            assertEquals(0, pcm[pcm.length - 1], e + " must fade out");
            assertTrue(pcm.length < Sounds.FORMAT.getSampleRate() * 2 * 2, e + " is longer than 2 seconds");
        }
    }
}
