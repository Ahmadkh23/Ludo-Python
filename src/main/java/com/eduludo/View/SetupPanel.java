package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.QuestionHelp;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.ai.AiLevel;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Game setup: number of players (2-4), difficulty, and for each player a name, a unique colour and whether the
 * computer plays. Input is checked here for a friendly message, and again by {@link Game.Builder}.
 */
public final class SetupPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Implemented by the AppController. */
    public interface Actions {
        void startGame(Difficulty difficulty, List<Game.PlayerSpec> players);

        /** Starts a game whose computer players play at the given strength (SRS FR-1.5). */
        default void startGame(Difficulty difficulty, AiLevel aiLevel, QuestionHelp help,
                               List<Game.PlayerSpec> players) {
            startGame(difficulty, aiLevel, players);
        }

        default void startGame(Difficulty difficulty, AiLevel aiLevel, List<Game.PlayerSpec> players) {
            startGame(difficulty, players);
        }

        void back();

        /** The saved player profiles (SRS FR-12.1); none by default. */
        default List<com.eduludo.Model.Profile> profiles() {
            return List.of();
        }

        /** Opens the profile manager. */
        default void manageProfiles() {
        }

        /**
         * Why no game can start with the current question bank (SRS FR-1.7, FR-5.1: at least 30 questions and at
         * least 10 per level), or null when the bank is usable.
         */
        default String bankProblem() {
            return null;
        }
    }

    private final transient Actions actions;

    private final JComboBox<Integer> count = new JComboBox<>(new Integer[] {2, 3, 4});
    private final JRadioButton[] levels = new JRadioButton[Difficulty.values().length];
    private final JComboBox<AiLevel> aiLevel = new JComboBox<>(AiLevel.values());
    private static final int[] SECONDS = {0, 30, 60, 90};
    private final JComboBox<String> questionTime = new JComboBox<>(
            new String[] {"No time limit", "30 seconds", "60 seconds", "90 seconds"});
    private final JCheckBox fiftyFifty = new JCheckBox("50:50 once per player", true);
    private final JTextField[] names = new JTextField[4];
    private final transient List<JComboBox<PlayerColor>> colors = new ArrayList<>();
    private final JCheckBox[] computer = new JCheckBox[4];
    private final JPanel[] rows = new JPanel[4];
    private final JLabel error = Theme.label(" ", Theme.BODY_BOLD, Theme.DANGER);
    private final RoundButton start = RoundButton.primary("Start game");

    /** Middles of the four podiums in the picture, and where one seat ends and the next one begins. */
    private static final int[] SEATS = {310, 632, 954, 1277};
    private static final int[] SEAT_CUTS = {150, 480, 800, 1120, 1414};
    /** From the heads of the snakes to the lower edge of the podiums. */
    private static final int HEADS = 440;
    private static final int PODIUMS = 842;
    private static final int SEAT_HEIGHT = 100;
    private static final int LEVEL_HEIGHT = 84;

    private final JLabel title = Theme.label("Set up your table", Theme.TITLE.deriveFont(30f), Theme.TEXT);
    private final JPanel heading = new JPanel(new BorderLayout());
    private final Theme.CardPanel bar = new Theme.CardPanel(new BorderLayout(0, 10));
    private double sceneX;
    private double sceneY;
    private double sceneScale = 1;
    private transient java.awt.image.BufferedImage scene;
    private transient List<Object> sceneKey;

    public SetupPanel(Actions actions) {
        super(null);
        this.actions = actions;
        setOpaque(true);
        setBackground(Theme.BACKGROUND);
        heading.setOpaque(false);
        heading.add(title, BorderLayout.NORTH);
        heading.add(Theme.label("Choose a level and who's playing.", Theme.BODY, Theme.TEXT), BorderLayout.CENTER);
        add(heading);

        count.setSelectedItem(4);
        count.setBackground(Theme.PANEL);
        count.setForeground(Theme.TEXT);
        count.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                label.setOpaque(true);
                label.setBackground(isSelected ? Theme.PRIMARY : Theme.PANEL);
                label.setForeground(isSelected ? Theme.readableText(Theme.PRIMARY, Theme.WHITE) : Theme.TEXT);
                return label;
            }
        });
        count.addActionListener(e -> updateRows());
        ButtonGroup group = new ButtonGroup();
        String[] descriptions = {
                "Easy - classic 52-square board, normal die",
                "Medium - +64-square ring, questions, surprises, Boost die",
                "Hard - +72-square ring, more questions and surprises, UltraBoost die"};
        for (Difficulty d : Difficulty.values()) {
            JRadioButton rb = new LevelCard(descriptions[d.ordinal()], d);
            group.add(rb);
            levels[d.ordinal()] = rb;
            add(rb);
        }
        levels[Difficulty.EASY.ordinal()].setSelected(true);
        aiLevel.setSelectedItem(AiLevel.MEDIUM);
        aiLevel.setName("aiLevel");
        aiLevel.setBackground(Theme.PANEL);
        aiLevel.setForeground(Theme.TEXT);
        aiLevel.setToolTipText("Easy: random moves, 50% correct answers. Medium: simple priorities, 70%. "
                + "Hard: scores every move, 90%.");
        questionTime.setName("questionTime");
        questionTime.setBackground(Theme.PANEL);
        questionTime.setForeground(Theme.TEXT);
        questionTime.setToolTipText("A question that is not answered in time counts as wrong");
        fiftyFifty.setName("fiftyFifty");
        fiftyFifty.setOpaque(false);
        fiftyFifty.setFont(Theme.BODY);
        fiftyFifty.setForeground(Theme.TEXT);
        fiftyFifty.setToolTipText("Every person may remove two wrong answers from one question per game");
        JPanel options = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        options.setOpaque(false);
        option(options, "Players", count);
        option(options, "Computer level", aiLevel);
        option(options, "Questions", questionTime);
        options.add(fiftyFifty);

        PlayerColor[] all = PlayerColor.values();
        for (int i = 0; i < 4; i++) {
            names[i] = new JTextField("Player " + (i + 1), 14);
            names[i].setFont(Theme.BODY);
            names[i].setBackground(Theme.PANEL);
            names[i].setForeground(Theme.TEXT);
            names[i].setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                    BorderFactory.createEmptyBorder(3, 8, 3, 8)));
            ((AbstractDocument) names[i].getDocument()).setDocumentFilter(new MaxLength(Game.Builder.MAX_NAME_LENGTH));
            JComboBox<PlayerColor> cb = new JComboBox<>(all);
            cb.setSelectedItem(all[i]);
            cb.setRenderer(new ColorRenderer());
            colors.add(cb);
            computer[i] = new JCheckBox();
            computer[i].setText("AI");
            computer[i].setToolTipText("Play this seat with a computer opponent");
            computer[i].setForeground(Theme.TEXT);
            computer[i].setFont(Theme.SMALL);
            computer[i].setOpaque(false);
            int seat = i;
            computer[i].addActionListener(e -> nameComputerSeat(seat));
            cb.addActionListener(e -> nameComputerSeat(seat));
            rows[i] = new SeatCard(names[i], cb, computer[i], i);
            add(rows[i]);
        }

        JPanel south = new JPanel(new BorderLayout(16, 0));
        south.setOpaque(false);
        error.setHorizontalAlignment(JLabel.RIGHT);
        south.add(error, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        RoundButton back = RoundButton.secondary("Back");
        back.setThemeIcon("back", 24);
        start.setBase(Theme.ACCENT_GOLD);
        start.setTextColor(Theme.TEXT_ON_LIGHT);
        start.setFont(Theme.SUBHEADING);
        start.setThemeIcon("pawn", 21);
        back.addActionListener(e -> actions.back());
        start.addActionListener(e -> {
            String problem = validateInput();
            if (problem != null) {
                error.setText(problem);
                return;
            }
            error.setText(" ");
            actions.startGame(selectedDifficulty(), (AiLevel) aiLevel.getSelectedItem(),
                    new QuestionHelp(SECONDS[questionTime.getSelectedIndex()], fiftyFifty.isSelected()), players());
        });
        RoundButton profiles = RoundButton.secondary("Profiles");
        profiles.setToolTipText("Create, recolour or delete player profiles (optional)");
        profiles.addActionListener(e -> actions.manageProfiles());
        buttons.add(profiles);
        buttons.add(back);
        buttons.add(start);
        south.add(ThemeToggle.forFooter(), BorderLayout.WEST);
        south.add(buttons, BorderLayout.EAST);
        bar.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        bar.add(options, BorderLayout.NORTH);
        bar.add(south, BorderLayout.SOUTH);
        add(bar, 0); // the number of players comes first, as on the screen before
        updateRows();
        // SRS FR-1.7: Start stays disabled while a field is invalid, and the reason is shown at once.
        javax.swing.event.DocumentListener check = new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                updateStart();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                updateStart();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                updateStart();
            }
        };
        for (int i = 0; i < 4; i++) {
            int seat = i;
            names[i].getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent e) {
                    javax.swing.SwingUtilities.invokeLater(() -> applyProfileColour(actions, seat));
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent e) {
                    javax.swing.SwingUtilities.invokeLater(() -> applyProfileColour(actions, seat));
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent e) {
                }
            });
            names[i].getDocument().addDocumentListener(check);
            colors.get(i).addActionListener(e -> {
                updateStart();
                repaint(); // the snake changes its colour
            });
            computer[i].addActionListener(e -> updateStart());
        }
        count.addActionListener(e -> updateStart());
        updateStart();
    }

    /**
     * SRS FR-12.1: when the name typed for a person matches a profile (ignoring case), that seat takes the
     * profile's preferred colour; if another seat uses it, the first free colour (SRS FR-1.3).
     */
    void applyProfileColour(Actions actions, int seat) {
        if (computer[seat].isSelected()) {
            return;
        }
        String typed = names[seat].getText().strip();
        for (com.eduludo.Model.Profile p : actions.profiles()) {
            if (p.name().equalsIgnoreCase(typed)) {
                int active = (Integer) count.getSelectedItem();
                java.util.Set<Object> used = new java.util.HashSet<>();
                for (int j = 0; j < active; j++) {
                    if (j != seat) {
                        used.add(colors.get(j).getSelectedItem());
                    }
                }
                if (!used.contains(p.colour())) {
                    colors.get(seat).setSelectedItem(p.colour());
                    return;
                }
                // SRS FR-1.3: on a conflict the first free colour is assigned.
                for (PlayerColor c : PlayerColor.values()) {
                    if (!used.contains(c)) {
                        colors.get(seat).setSelectedItem(c);
                        return;
                    }
                }
                return;
            }
        }
    }

    /** Enables Start only for a valid setup and shows what is wrong otherwise. */
    private void updateStart() {
        String problem = validateInput();
        start.setEnabled(problem == null);
        start.setToolTipText(problem);
        error.setText(problem == null ? " " : problem);
        updateAiLevel();
    }

    /** The computer level only matters when at least one playing seat is a computer. */
    private void updateAiLevel() {
        int n = (Integer) count.getSelectedItem();
        boolean anyComputer = false;
        for (int i = 0; i < n; i++) {
            anyComputer |= computer[i].isSelected();
        }
        aiLevel.setEnabled(anyComputer);
        aiLevel.setToolTipText(anyComputer
                ? "Easy: random moves, 50% correct answers. Medium: simple priorities, 70%. Hard: scores every move, 90%."
                : "Tick AI for a seat to choose how strong the computer plays.");
    }

    /** The snakes stand in the middle, the levels above them and a card for every player below its snake. */
    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        int gap = h < 700 ? 6 : 10;
        Dimension bottom = bar.getPreferredSize();
        int barWidth = Math.min(w - 2 * gap, Math.max(1120, bottom.width));
        int barTop = h - bottom.height - gap;
        int seatTop = barTop - gap - SEAT_HEIGHT;
        int headingHeight = h < 700 ? 58 : 66;
        int levelTop = gap + headingHeight + 4;
        int levelBottom = levelTop + LEVEL_HEIGHT;
        sceneScale = Math.max(0.2, Math.min(w / BoardScene.WIDTH, (seatTop - levelBottom - 8.0) / (PODIUMS - HEADS)));
        sceneX = (w - BoardScene.WIDTH * sceneScale) / 2;
        sceneY = seatTop - 4 - PODIUMS * sceneScale;
        int left = (int) (sceneX + 155 * sceneScale);
        heading.setBounds(left, gap, Math.max(300, w / 2), headingHeight);
        int right = (int) (sceneX + 1432 * sceneScale);
        if (w - 2 * left < 760) { // a small window: the cards use all of it
            left = 24;
            right = w - 24;
            heading.setLocation(left, gap);
        }
        int levelWidth = (right - left - 2 * 12) / 3;
        for (int i = 0; i < levels.length; i++) {
            levels[i].setBounds(left + i * (levelWidth + 12), levelTop, levelWidth, LEVEL_HEIGHT);
        }
        double seatWidth = Math.min(262, 322 * sceneScale - 10);
        boolean apart = seatWidth < 186; // too little room below the snakes: the cards share the whole width
        if (apart) {
            seatWidth = Math.min(262, (w - 48 - 3 * 10) / 4.0);
        }
        for (int i = 0; i < rows.length; i++) {
            double middle = apart ? w / 2.0 + (i - 1.5) * (seatWidth + 10) : sceneX + SEATS[i] * sceneScale;
            rows[i].setBounds((int) (middle - seatWidth / 2), seatTop, (int) seatWidth, SEAT_HEIGHT);
        }
        bar.setBounds((w - barWidth) / 2, barTop, barWidth, bottom.height);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(1100, 700);
    }

    /** The stage with a snake in the chosen colour for every player. */
    @Override
    protected void paintComponent(java.awt.Graphics graphics) {
        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
        PlayerColor[] chosen = new PlayerColor[4];
        for (int i = 0; i < (Integer) count.getSelectedItem(); i++) {
            chosen[i] = (PlayerColor) colors.get(i).getSelectedItem();
        }
        double scale = Math.max(1, g.getTransform().getScaleX());
        List<Object> key = List.of(java.util.Arrays.toString(chosen), getWidth(), getHeight(), scale, sceneScale, sceneY,
                Theme.isDarkMode());
        if (scene == null || !key.equals(sceneKey)) {
            scene = new java.awt.image.BufferedImage(Math.max(1, (int) Math.ceil(getWidth() * scale)),
                    Math.max(1, (int) Math.ceil(getHeight() * scale)), java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D s = scene.createGraphics();
            s.scale(scale, scale);
            BoardCanvas.paintScene(s, ScenePictures.cast("setup", chosen, SEAT_CUTS), sceneX, sceneY, sceneScale,
                    getWidth(), getHeight());
            s.dispose();
            sceneKey = key;
        }
        g.drawImage(scene, java.awt.geom.AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
        g.dispose();
    }

    private static void option(JPanel row, String text, JComboBox<?> box) {
        JLabel label = Theme.label(text, Theme.BODY_BOLD, Theme.TEXT);
        label.setLabelFor(box);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        row.add(label);
        box.setPreferredSize(new Dimension(Math.max(64, box.getPreferredSize().width + 22), 30));
        row.add(box);
        row.add(javax.swing.Box.createHorizontalStrut(20));
    }

    /** What a player chooses: name, colour, and whether the computer plays. The edge has the colour of the snake. */
    private final class SeatCard extends Theme.CardPanel {
        private static final long serialVersionUID = 1L;
        private final int seat;

        private SeatCard(JTextField name, JComboBox<PlayerColor> color, JCheckBox bot, int seat) {
            super(new GridLayout(2, 1, 0, 6));
            this.seat = seat;
            setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
            add(name);
            JPanel below = new JPanel(new BorderLayout(8, 0));
            below.setOpaque(false);
            below.add(color, BorderLayout.CENTER);
            below.add(bot, BorderLayout.EAST);
            add(below);
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            super.paintComponent(graphics);
            if (names[seat].isEnabled()) {
                java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(BoardScene.teamColour((PlayerColor) colors.get(seat).getSelectedItem()));
                g.setStroke(new java.awt.BasicStroke(2.5f));
                g.drawRoundRect(6, 6, getWidth() - 13, getHeight() - 13, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
                g.dispose();
            }
        }
    }

    /** A level as a big button: its name, what is in it, and a golden edge when it is chosen. */
    private static final class LevelCard extends JRadioButton {
        private static final long serialVersionUID = 1L;
        private final transient Difficulty level;

        private LevelCard(String text, Difficulty level) {
            super(text);
            this.level = level;
            setOpaque(false);
            setFont(Theme.BODY);
            setForeground(Theme.TEXT);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                    java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth() - 4;
            int h = getHeight() - 4;
            g.setColor(getModel().isRollover() ? Theme.SECONDARY_BUTTON : Theme.PANEL);
            g.fillRoundRect(2, 2, w - 1, h - 1, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
            g.setColor(isSelected() ? Theme.ACCENT_GOLD : isFocusOwner() ? Theme.PRIMARY : Theme.BORDER);
            g.setStroke(new java.awt.BasicStroke(isSelected() ? 3.5f : isFocusOwner() ? 2 : 1));
            g.drawRoundRect(2, 2, w - 1, h - 1, Theme.RADIUS_LARGE, Theme.RADIUS_LARGE);
            g.setColor(isSelected() ? Theme.ACCENT_GOLD : Theme.BORDER);
            g.setStroke(new java.awt.BasicStroke(2));
            g.drawOval(w - 28, 13, 15, 15);
            if (isSelected()) {
                g.fillOval(w - 24, 17, 8, 8);
            }
            g.setFont(Theme.SUBHEADING);
            g.setColor(Theme.textColor(com.eduludo.Model.QuestionLevel.values()[level.ordinal()]));
            g.drawString(level.displayName(), 18, 27);
            g.setFont(Theme.SMALL);
            g.setColor(Theme.TEXT);
            java.awt.FontMetrics fm = g.getFontMetrics();
            String line = "";
            int y = 46;
            for (String word : getText().substring(getText().indexOf(" - ") + 3).split(" ")) {
                if (!line.isEmpty() && fm.stringWidth(line + " " + word) > w - 30) {
                    g.drawString(line, 18, y);
                    y += fm.getHeight();
                    line = word;
                } else {
                    line = line.isEmpty() ? word : line + " " + word;
                }
            }
            g.drawString(line, 18, y);
            g.dispose();
        }
    }

    private void updateRows() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            boolean on = i < n;
            names[i].setEnabled(on);
            colors.get(i).setEnabled(on);
            computer[i].setEnabled(on);
        }
        repaint(); // the podiums of the other seats are empty
    }

    /** SRS FR-1.2: a computer seat is called "Computer-&lt;Colour&gt;"; unticking gives back an editable name. */
    private void nameComputerSeat(int seat) {
        boolean ai = computer[seat].isSelected();
        String current = names[seat].getText().strip();
        if (ai) {
            names[seat].setText(computerName((PlayerColor) colors.get(seat).getSelectedItem()));
        } else if (current.startsWith("Computer-")) {
            names[seat].setText("Player " + (seat + 1));
        }
        names[seat].setEditable(!ai);
    }

    /** The name of a computer seat, for example "Computer-Red". */
    public static String computerName(PlayerColor color) {
        return "Computer-" + color.displayName();
    }

    private Difficulty selectedDifficulty() {
        for (Difficulty d : Difficulty.values()) {
            if (levels[d.ordinal()].isSelected()) {
                return d;
            }
        }
        return Difficulty.EASY;
    }

    private List<Game.PlayerSpec> players() {
        int n = (Integer) count.getSelectedItem();
        List<Game.PlayerSpec> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(new Game.PlayerSpec(names[i].getText().strip(), (PlayerColor) colors.get(i).getSelectedItem(),
                    computer[i].isSelected()));
        }
        return list;
    }

    /** Returns null when the setup is valid, otherwise a message for the user. */
    String validateInput() {
        List<Game.PlayerSpec> list = players();
        Set<PlayerColor> used = EnumSet.noneOf(PlayerColor.class);
        Set<String> usedNames = new HashSet<>();
        for (Game.PlayerSpec p : list) {
            if (p.name().isEmpty()) {
                return "Every player needs a name.";
            }
            if (p.name().indexOf(',') >= 0 || p.name().indexOf('"') >= 0
                    || p.name().indexOf('\n') >= 0 || p.name().indexOf('\r') >= 0) {
                return "Names cannot contain commas, quotation marks or line breaks.";
            }
            if (!usedNames.add(p.name().toLowerCase(Locale.ROOT))) {
                return "Two players have the same name: " + p.name();
            }
            if (!used.add(p.color())) {
                return "Each player must choose a different colour.";
            }
        }
        if (list.stream().allMatch(Game.PlayerSpec::computer)) {
            return "At least one player must be a person.";
        }
        return actions == null ? null : actions.bankProblem();
    }

    /** Checks the setup again, e.g. after the question bank was changed in Question management. */
    public void refreshStart() {
        updateStart();
    }

    /** Restores the previous setup (used by "Play again"). */
    public void prefill(Difficulty difficulty, AiLevel computerLevel, List<Game.PlayerSpec> players) {
        levels[difficulty.ordinal()].setSelected(true);
        aiLevel.setSelectedItem(computerLevel);
        count.setSelectedItem(players.size());
        for (int i = 0; i < players.size(); i++) {
            names[i].setText(players.get(i).name());
            colors.get(i).setSelectedItem(players.get(i).color());
            computer[i].setSelected(players.get(i).computer());
            names[i].setEditable(!players.get(i).computer());
        }
        updateRows();
        updateStart();
    }

    /** Restores the question extras of the previous game (used by "Play again"). */
    public void prefillHelp(QuestionHelp help) {
        for (int i = 0; i < SECONDS.length; i++) {
            if (SECONDS[i] == help.seconds()) {
                questionTime.setSelectedIndex(i);
            }
        }
        fiftyFifty.setSelected(help.fiftyFifty());
    }

    /** Shows the colour name with a coloured square. */
    private static final class ColorRenderer extends DefaultListCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                                                      boolean focus) {
            JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
            if (value instanceof PlayerColor pc) {
                l.setText(pc.displayName());
                l.setIcon(new javax.swing.Icon() {
                    @Override
                    public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
                        g.setColor(BoardScene.teamColour(pc));
                        g.fillRoundRect(x, y, 14, 14, 4, 4);
                        g.setColor(Color.DARK_GRAY);
                        g.drawRoundRect(x, y, 14, 14, 4, 4);
                    }

                    @Override
                    public int getIconWidth() {
                        return 16;
                    }

                    @Override
                    public int getIconHeight() {
                        return 15;
                    }
                });
            }
            return l;
        }
    }

    /** Limits a text field to a maximum number of characters. */
    static final class MaxLength extends DocumentFilter {
        private final int max;

        MaxLength(int max) {
            this.max = max;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            String t = text == null ? "" : text;
            int allowed = max - (fb.getDocument().getLength() - length);
            if (allowed <= 0) {
                return;
            }
            super.replace(fb, offset, length, t.length() > allowed ? t.substring(0, allowed) : t, attrs);
        }
    }
}

