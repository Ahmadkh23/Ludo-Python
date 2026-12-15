package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.ai.AiLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Screen changes of Iteration 3 (SRS FR-1.2, FR-1.5, FR-8.5, FR-10.6). */
class Iteration3ViewTest {

    private interface Ui {
        void run() throws Exception;
    }

    private static void onEdt(Ui ui) throws Exception {
        Exception[] failure = new Exception[1];
        Error[] error = new Error[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                ui.run();
            } catch (Exception e) {
                failure[0] = e;
            } catch (Error e) {
                error[0] = e;
            }
        });
        if (error[0] != null) {
            throw error[0];
        }
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    private static <T> List<T> find(Component c, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (type.isInstance(c)) {
            out.add(type.cast(c));
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                out.addAll(find(child, type));
            }
        }
        return out;
    }

    private static <T extends Component> T named(Component root, Class<T> type, String name) {
        return find(root, type).stream().filter(c -> name.equals(c.getName())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("FR-1.2 / FR-1.5 a computer seat is named Computer-<Colour> and the chosen level is passed on")
    void computerSeatsAreNamedAfterTheirColourAndTheLevelIsPassedOn() throws Exception {
        List<AiLevel> levels = new ArrayList<>();
        List<List<Game.PlayerSpec>> started = new ArrayList<>();
        onEdt(() -> {
            SetupPanel panel = new SetupPanel(new SetupPanel.Actions() {
                @Override
                public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
                    throw new AssertionError("the level must be passed on");
                }

                @Override
                public void startGame(Difficulty d, AiLevel level, List<Game.PlayerSpec> players) {
                    levels.add(level);
                    started.add(players);
                }

                @Override
                public void back() {
                }
            });
            List<JTextField> names = find(panel, JTextField.class);
            List<JCheckBox> ai = find(panel, JCheckBox.class);
            ai.get(1).doClick();
            assertEquals("Computer-Green", names.get(1).getText());
            assertFalse(names.get(1).isEditable(), "the computer name is fixed");
            ai.get(1).doClick();
            assertEquals("Player 2", names.get(1).getText(), "unticking gives a normal name back");
            assertTrue(names.get(1).isEditable());
            ai.get(2).doClick();
            named(panel, JComboBox.class, "aiLevel").setSelectedItem(AiLevel.HARD);
            find(panel, AbstractButton.class).stream().filter(b -> "Start game".equals(b.getText())).findFirst()
                    .orElseThrow().doClick();
        });
        assertEquals(List.of(AiLevel.HARD), levels);
        assertEquals("Computer-Yellow", started.get(0).get(2).name());
        assertTrue(started.get(0).get(2).computer());
    }

    @Test
    @DisplayName("FR-1.7 Start is disabled while the setup is invalid and says why")
    void startIsDisabledWhileTheSetupIsInvalid() throws Exception {
        onEdt(() -> {
            SetupPanel panel = new SetupPanel(new SetupPanel.Actions() {
                @Override
                public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
                }

                @Override
                public void back() {
                }
            });
            AbstractButton start = find(panel, AbstractButton.class).stream()
                    .filter(b -> "Start game".equals(b.getText())).findFirst().orElseThrow();
            List<JTextField> names = find(panel, JTextField.class);
            assertTrue(start.isEnabled(), "the default setup is valid");
            names.get(0).setText(" ");
            assertFalse(start.isEnabled(), "blank name");
            assertEquals("Every player needs a name.", start.getToolTipText());
            names.get(0).setText("player 2");
            assertFalse(start.isEnabled(), "same name as player 2, ignoring case");
            names.get(0).setText("Dana");
            assertTrue(start.isEnabled(), "valid again");
            for (JCheckBox ai : find(panel, JCheckBox.class)) {
                ai.doClick();
            }
            assertFalse(start.isEnabled(), "FR-1.1 at least one seat must be a person");
        });
    }

    @Test
    @DisplayName("FR-8.5 the history can be filtered by player name together with the level")
    void historyFiltersByPlayerName() throws Exception {
        GameRecord a = record(Difficulty.EASY, "Dana", "Omar");
        GameRecord b = record(Difficulty.HARD, "Kasem", "dana2");
        GameRecord c = record(Difficulty.EASY, "Ahmad", "Kasem");
        onEdt(() -> {
            HistoryPanel panel = new HistoryPanel(() -> { });
            panel.setRecords(List.of(a, b, c));
            JTable table = find(panel, JTable.class).get(0);
            assertEquals(3, table.getRowCount());
            named(panel, JTextField.class, "playerFilter").setText("DANA");
            assertEquals(2, table.getRowCount(), "name contains the text, case ignored");
            find(panel, JComboBox.class).get(0).setSelectedIndex(1); // Easy
            assertEquals(1, table.getRowCount(), "both filters together");
            named(panel, JTextField.class, "playerFilter").setText("nobody");
            assertEquals(0, table.getRowCount());
        });
    }

    @Test
    @DisplayName("FR-10.6 the question list can be filtered by topic")
    void adminListFiltersByTopic() throws Exception {
        onEdt(() -> {
            AdminPanel panel = new AdminPanel();
            panel.setQuestions(List.of(question(1, "Testing"), question(2, "Scrum"), question(3, "Testing")));
            JComboBox<?> topics = named(panel, JComboBox.class, "topicFilter");
            assertEquals(3, topics.getItemCount(), "All topics + 2 topics");
            JTable table = find(panel, JTable.class).get(0);
            topics.setSelectedItem("Testing");
            assertEquals(2, table.getRowCount());
            topics.setSelectedItem("Scrum");
            assertEquals(1, table.getRowCount());
            topics.setSelectedIndex(0);
            assertEquals(3, table.getRowCount());
        });
    }

    private static GameRecord record(Difficulty d, String first, String second) {
        return new GameRecord("x", LocalDateTime.of(2026, 12, 1, 10, 0), d, 60, List.of(
                new GameRecord.RankedPlayer(1, first, PlayerColor.RED, false),
                new GameRecord.RankedPlayer(2, second, PlayerColor.GREEN, false)));
    }

    private static Question question(int id, String topic) {
        return new Question(id, QuestionLevel.EASY, topic, "Question " + id, List.of("a", "b", "c", "d"), 0);
    }
}
