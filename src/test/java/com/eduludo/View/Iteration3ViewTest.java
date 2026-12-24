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
            List<JCheckBox> ai = find(panel, JCheckBox.class).stream().filter(c -> "AI".equals(c.getText())).toList();
            ai.get(1).doClick();
            assertEquals("Computer-Green", names.get(1).getText());
            assertFalse(names.get(1).isEditable(), "the computer name is fixed");
            ai.get(1).doClick();
            assertEquals("Player 2", names.get(1).getText(), "unticking gives a normal name back");
            assertTrue(names.get(1).isEditable());
            assertFalse(named(panel, JComboBox.class, "aiLevel").isEnabled(), "no computer seat: the level box is off");
            ai.get(2).doClick();
            assertTrue(named(panel, JComboBox.class, "aiLevel").isEnabled(), "a computer seat turns the level box on");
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
            names.get(0).setText("ABCDEFGHIJKLMNOPQRSTU"); // 21 characters
            assertEquals(20, names.get(0).getText().length(), "FR-1.2 the name field takes at most 20 characters");
            names.get(0).setText("player 2");
            assertFalse(start.isEnabled(), "same name as player 2, ignoring case");
            names.get(0).setText("Dana,Levi");
            assertFalse(start.isEnabled(), "FR-1.2 a comma is not allowed");
            assertEquals("Names cannot contain commas, quotation marks or line breaks.", start.getToolTipText());
            names.get(0).setText("Say \"hi\"");
            assertFalse(start.isEnabled(), "FR-1.2 a quotation mark is not allowed");
            names.get(0).setText("Dana");
            assertTrue(start.isEnabled(), "valid again");
            for (JCheckBox ai : find(panel, JCheckBox.class)) {
                if (!"AI".equals(ai.getText())) {
                    continue;
                }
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
    @DisplayName("FR-12.1 typing a profile name gives that seat the profile's preferred colour")
    void aProfileNameSelectsItsPreferredColour() throws Exception {
        List<com.eduludo.Model.Profile> saved = List.of(new com.eduludo.Model.Profile("Dana", PlayerColor.BLUE));
        SetupPanel.Actions actions = new SetupPanel.Actions() {
            @Override
            public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
            }

            @Override
            public void back() {
            }

            @Override
            public List<com.eduludo.Model.Profile> profiles() {
                return saved;
            }
        };
        SetupPanel[] panel = new SetupPanel[1];
        onEdt(() -> {
            panel[0] = new SetupPanel(actions);
            // 4 seats use Red, Green, Yellow and Blue: Blue is taken by seat 4, so seat 1 gets the first free colour (Red)
            find(panel[0], JTextField.class).get(0).setText("dana");
            panel[0].applyProfileColour(actions, 0);
            assertEquals(PlayerColor.RED, colourOfSeat1(panel[0]), "the preferred colour is used by another seat");
            find(panel[0], JComboBox.class).stream().filter(c -> c.getItemAt(0) instanceof Integer).findFirst()
                    .orElseThrow().setSelectedItem(2); // 2 players: Blue is free now
            panel[0].applyProfileColour(actions, 0);
        });
        onEdt(() -> {
            assertEquals(PlayerColor.BLUE, colourOfSeat1(panel[0]), "seat 1 now uses Dana's colour");
        });
    }

    @Test
    @DisplayName("SRS 3.1.1 / FR-12.1 the main menu opens the player profiles")
    void theMainMenuOpensTheProfiles() throws Exception {
        int[] opened = {0};
        onEdt(() -> {
            StartPanel menu = new StartPanel(new StartPanel.Actions() {
                @Override public void newGame() { }
                @Override public void resumeGame() { }
                @Override public void statistics() { }
                @Override public void history() { }
                @Override public void questionManager() { }
                @Override public void rules() { }
                @Override public void exit() { }
                @Override public void manageProfiles() { opened[0]++; }
            });
            find(menu, AbstractButton.class).stream().filter(b -> "Player profiles".equals(b.getText()))
                    .findFirst().orElseThrow().doClick();
        });
        assertEquals(1, opened[0]);
    }

    @Test
    @DisplayName("SRS 3.1.1 the game screen has a Pause button that pauses the game")
    void theGameScreenHasAPauseButton() throws Exception {
        int[] paused = {0};
        onEdt(() -> {
            GamePanel panel = new GamePanel();
            Game game = Game.builder()
                    .board(com.eduludo.Model.BoardFactory.createLayout(Difficulty.EASY))
                    .addPlayer("Ann", PlayerColor.RED, false)
                    .addPlayer("Ben", PlayerColor.GREEN, false)
                    .build();
            panel.bind(game, new GamePanel.Actions() {
                @Override public void roll() { }
                @Override public void pieceClicked(com.eduludo.Model.Piece piece) { }
                @Override public void quit() { }
                @Override public void showRules() { }
                @Override public void pause() { paused[0]++; }
            });
            AbstractButton pause = find(panel, AbstractButton.class).stream()
                    .filter(b -> "Pause".equals(b.getText())).findFirst().orElseThrow();
            pause.doClick();
        });
        assertEquals(1, paused[0]);
    }

    @Test
    @DisplayName("FR-1.7 Start stays disabled while the question bank is too small")
    void startIsDisabledWhileTheBankIsTooSmall() throws Exception {
        String problem = "The question bank needs at least 30 questions and 10 per level (now 25; Hard: 5).";
        SetupPanel.Actions actions = new SetupPanel.Actions() {
            @Override
            public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
            }

            @Override
            public void back() {
            }

            @Override
            public String bankProblem() {
                return problem;
            }
        };
        onEdt(() -> {
            SetupPanel panel = new SetupPanel(actions);
            AbstractButton start = find(panel, AbstractButton.class).stream()
                    .filter(b -> "Start game".equals(b.getText())).findFirst().orElseThrow();
            assertFalse(start.isEnabled(), "a valid setup cannot start with a too small bank");
            assertEquals(problem, start.getToolTipText());
        });
    }

    @Test
    @DisplayName("FR-1.3 on a colour conflict the profile's seat gets the first free colour")
    void aColourConflictGivesTheFirstFreeColour() throws Exception {
        List<com.eduludo.Model.Profile> saved = List.of(new com.eduludo.Model.Profile("Dana", PlayerColor.GREEN));
        SetupPanel.Actions actions = new SetupPanel.Actions() {
            @Override
            public void startGame(Difficulty d, List<Game.PlayerSpec> players) {
            }

            @Override
            public void back() {
            }

            @Override
            public List<com.eduludo.Model.Profile> profiles() {
                return saved;
            }
        };
        onEdt(() -> {
            SetupPanel panel = new SetupPanel(actions);
            find(panel, JComboBox.class).stream().filter(c -> c.getItemAt(0) instanceof Integer).findFirst()
                    .orElseThrow().setSelectedItem(3); // seats: 1 Red, 2 Green, 3 Yellow
            seatColours(panel).get(0).setSelectedItem(PlayerColor.BLUE); // seat 1 Blue; Red is free now
            find(panel, JTextField.class).get(0).setText("Dana");
            panel.applyProfileColour(actions, 0);
            assertEquals(PlayerColor.RED, colourOfSeat1(panel), "Green is used by seat 2; Red is the first free colour");
        });
    }

    @SuppressWarnings("unchecked")
    private static List<JComboBox<Object>> seatColours(SetupPanel panel) {
        List<JComboBox<Object>> out = new ArrayList<>();
        for (JComboBox<?> c : find(panel, JComboBox.class)) {
            if (c.getItemCount() == PlayerColor.values().length && c.getItemAt(0) instanceof PlayerColor) {
                out.add((JComboBox<Object>) c);
            }
        }
        return out;
    }

    @Test
    @DisplayName("FR-12.2 Statistics tables can be sorted and an empty history says \"No games played yet\"")
    void statisticsAreSortableAndSayWhenEmpty() throws Exception {
        onEdt(() -> {
            com.eduludo.service.stats.StatisticsService service =
                    new com.eduludo.service.stats.StatisticsService(null);
            StatisticsPanel panel = new StatisticsPanel(new StatisticsPanel.Actions() {
                @Override
                public void levelChanged(Difficulty level) {
                }

                @Override
                public void back() {
                }
            });
            List<GameRecord> none = List.of();
            List<ReportTableAdapter<?>> tables = new ArrayList<>();
            for (com.eduludo.service.stats.StatisticsReport<?> r : service.reports(null)) {
                tables.add(ReportTableAdapter.of(r, none));
            }
            panel.show(null, service.overview(none, null), tables,
                    new com.eduludo.service.stats.PlayerStandingsReport(null).build(none));
            assertEquals("No games played yet", named(panel, javax.swing.JLabel.class, "noGames").getText());
            for (JTable t : find(panel, JTable.class)) {
                assertTrue(t.getRowSorter() != null, "sortable: " + t.getName());
            }
            List<GameRecord> games = List.of(record(Difficulty.EASY, "Dana", "Omar"),
                    record(Difficulty.EASY, "Omar", "Dana"), record(Difficulty.EASY, "Omar", "Kasem"));
            tables.clear();
            for (com.eduludo.service.stats.StatisticsReport<?> r : service.reports(null)) {
                tables.add(ReportTableAdapter.of(r, games));
            }
            panel.show(null, service.overview(games, null), tables,
                    new com.eduludo.service.stats.PlayerStandingsReport(null).build(games));
            assertTrue(find(panel, javax.swing.JLabel.class).stream().noneMatch(l -> "noGames".equals(l.getName())));
            JTable players = find(panel, JTable.class).get(0);
            int name = players.getColumnModel().getColumnIndex(players.getColumnName(0));
            players.getRowSorter().toggleSortOrder(name); // sort by name, A to Z
            assertEquals("Dana", players.getValueAt(0, 0));
            players.getRowSorter().toggleSortOrder(name); // Z to A
            assertEquals("Omar", players.getValueAt(0, 0));
        });
    }

    @Test
    @DisplayName("FR-4.6 pieces walk at 4 to 8 squares per second")
    void piecesWalkAtFourToEightSquaresPerSecond() {
        assertTrue(BoardCanvas.SQUARES_PER_SECOND >= 4 && BoardCanvas.SQUARES_PER_SECOND <= 8,
                "speed " + BoardCanvas.SQUARES_PER_SECOND);
    }

    @Test
    @DisplayName("NFR-08 every token has a badge with its colour letter and number")
    void everyTokenHasALetterBadge() {
        Game game = Game.builder().difficulty(Difficulty.EASY).random(new java.util.Random(1))
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0))
                .addPlayer("Dana", PlayerColor.RED, false).addPlayer("Omar", PlayerColor.BLUE, false).build();
        List<String> badges = new ArrayList<>();
        for (com.eduludo.Model.Player p : game.players()) {
            for (com.eduludo.Model.Piece piece : p.pieces()) {
                badges.add(BoardCanvas.badgeText(piece));
            }
        }
        assertEquals(List.of("R1", "R2", "R3", "R4", "B1", "B2", "B3", "B4"), badges);
    }

    private static Object colourOfSeat1(SetupPanel panel) {
        return find(panel, JComboBox.class).stream()
                .filter(c -> c.getItemCount() == PlayerColor.values().length && c.getItemAt(0) instanceof PlayerColor)
                .findFirst().orElseThrow().getSelectedItem();
    }

    @Test
    @DisplayName("FR-12.1 the profile screen creates, recolours and deletes profiles")
    void theProfileScreenCreatesAndDeletes() throws Exception {
        com.eduludo.service.ProfileService service = new com.eduludo.service.ProfileService(
                com.eduludo.persistence.ProfileRepository.inMemory());
        ProfilesPanel.Actions actions = new ProfilesPanel.Actions() {
            @Override
            public List<com.eduludo.Model.Profile> profiles() {
                return service.list();
            }

            @Override
            public String create(String name, PlayerColor colour) {
                try {
                    service.create(name, colour);
                    return null;
                } catch (IllegalArgumentException e) {
                    return e.getMessage();
                }
            }

            @Override
            public String changeColour(String name, PlayerColor colour) {
                service.changeColour(name, colour);
                return null;
            }

            @Override
            public String delete(String name) {
                service.delete(name);
                return null;
            }
        };
        onEdt(() -> {
            ProfilesPanel panel = new ProfilesPanel(actions);
            named(panel, JTextField.class, "profileName").setText("Omar");
            named(panel, JComboBox.class, "profileColour").setSelectedItem(PlayerColor.YELLOW);
            click(panel, "Create");
            assertEquals(1, named(panel, javax.swing.JList.class, "profiles").getModel().getSize());
            click(panel, "Create");
            assertTrue(panel.status().contains("already exists"), panel.status());
            named(panel, JComboBox.class, "profileColour").setSelectedItem(PlayerColor.RED);
            click(panel, "Change colour");
            assertEquals(PlayerColor.RED, service.find("omar").orElseThrow().colour());
            click(panel, "Delete");
            assertEquals(0, named(panel, javax.swing.JList.class, "profiles").getModel().getSize());
        });
    }

    private static void click(Component root, String text) {
        find(root, AbstractButton.class).stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow()
                .doClick();
    }

    @Test
    @DisplayName("FR-8.5 the history table shows gameID, date and time, level, duration and places")
    void historyShowsTheGameId() throws Exception {
        onEdt(() -> {
            HistoryPanel panel = new HistoryPanel(() -> { });
            panel.setRecords(List.of(record(Difficulty.MEDIUM, "Dana", "Omar")));
            JTable table = find(panel, JTable.class).get(0);
            assertEquals("Game ID", table.getColumnName(0));
            assertEquals("x", table.getValueAt(0, 0));
            assertEquals(List.of("Game ID", "Date", "Level", "Time", "Winner", "Ranking"),
                    java.util.stream.IntStream.range(0, table.getColumnCount())
                            .mapToObj(table::getColumnName).toList());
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
