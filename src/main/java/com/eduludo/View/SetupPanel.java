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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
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

    public SetupPanel(Actions actions) {
        super(new GridBagLayout());
        this.actions = actions;
        setOpaque(false);
        JPanel card = new JPanel(new BorderLayout(0, 16));
        card.setBackground(Theme.PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(28, 34, 28, 34)));
        JPanel heading = new JPanel(new BorderLayout(14, 0));
        heading.setOpaque(false);
        JLabel mark = new JLabel(Theme.assetIcon("pawn"));
        mark.setOpaque(true);
        mark.setBackground(Theme.PRIMARY);
        mark.setBorder(BorderFactory.createEmptyBorder(9, 9, 9, 9));
        heading.add(mark, BorderLayout.WEST);
        JPanel headingText = new JPanel(new GridLayout(0, 1, 0, 3));
        headingText.setOpaque(false);
        headingText.add(Theme.label("Set up your table", Theme.HEADING, Theme.TEXT));
        headingText.add(Theme.label("Choose a level and who's playing.", Theme.SMALL, Theme.MUTED));
        heading.add(headingText, BorderLayout.CENTER);
        card.add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 4, 6, 4);
        gc.anchor = GridBagConstraints.WEST;
        gc.gridx = 0;
        gc.gridy = 0;
        form.add(Theme.label("Players", Theme.BODY_BOLD, Theme.TEXT), gc);
        gc.gridx = 1;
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
        form.add(count, gc);

        gc.gridx = 0;
        gc.gridy++;
        gc.anchor = GridBagConstraints.NORTHWEST;
        form.add(Theme.label("Level", Theme.BODY_BOLD, Theme.TEXT), gc);
        gc.gridx = 1;
        JPanel levelPanel = new JPanel(new GridLayout(0, 1, 0, 2));
        levelPanel.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        String[] descriptions = {
                "Easy - classic 52-square board, normal die",
                "Medium - +64-square ring, questions, surprises, Boost die",
                "Hard - +72-square ring, more questions and surprises, UltraBoost die"};
        for (Difficulty d : Difficulty.values()) {
            JRadioButton rb = new JRadioButton(descriptions[d.ordinal()]);
            rb.setOpaque(false);
            rb.setFont(Theme.BODY);
            rb.setForeground(Theme.TEXT);
            rb.setIconTextGap(10);
            group.add(rb);
            levels[d.ordinal()] = rb;
            levelPanel.add(rb);
        }
        levels[Difficulty.EASY.ordinal()].setSelected(true);
        form.add(levelPanel, gc);

        gc.gridx = 0;
        gc.gridy++;
        gc.anchor = GridBagConstraints.WEST;
        form.add(Theme.label("Computer level", Theme.BODY_BOLD, Theme.TEXT), gc);
        gc.gridx = 1;
        aiLevel.setSelectedItem(AiLevel.MEDIUM);
        aiLevel.setName("aiLevel");
        aiLevel.setBackground(Theme.PANEL);
        aiLevel.setForeground(Theme.TEXT);
        aiLevel.setToolTipText("Easy: random moves, 50% correct answers. Medium: simple priorities, 70%. "
                + "Hard: scores every move, 90%.");
        form.add(aiLevel, gc);

        gc.gridx = 0;
        gc.gridy++;
        form.add(Theme.label("Questions", Theme.BODY_BOLD, Theme.TEXT), gc);
        gc.gridx = 1;
        questionTime.setName("questionTime");
        questionTime.setBackground(Theme.PANEL);
        questionTime.setForeground(Theme.TEXT);
        questionTime.setToolTipText("A question that is not answered in time counts as wrong");
        fiftyFifty.setName("fiftyFifty");
        fiftyFifty.setOpaque(false);
        fiftyFifty.setFont(Theme.BODY);
        fiftyFifty.setForeground(Theme.TEXT);
        fiftyFifty.setToolTipText("Every person may remove two wrong answers from one question per game");
        JPanel questionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        questionRow.setOpaque(false);
        questionRow.add(questionTime);
        questionRow.add(javax.swing.Box.createHorizontalStrut(14));
        questionRow.add(fiftyFifty);
        form.add(questionRow, gc);

        gc.gridx = 0;
        gc.gridy++;
        gc.gridwidth = 2;
        gc.fill = GridBagConstraints.HORIZONTAL;
        JPanel table = new JPanel(new GridLayout(0, 1, 0, 7));
        table.setOpaque(false);
        JPanel header = row(Theme.label("Name", Theme.SMALL, Theme.MUTED), Theme.label("Colour", Theme.SMALL, Theme.MUTED),
                Theme.label("Computer", Theme.SMALL, Theme.MUTED));
        table.add(header);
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
            rows[i] = row(names[i], cb, computer[i]);
            rows[i].setBackground(i % 2 == 0 ? Theme.PANEL : Theme.SETUP_ALTERNATE);
            rows[i].setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.color(all[i])),
                    BorderFactory.createEmptyBorder(4, 8, 4, 4)));
            rows[i].setOpaque(true);
            table.add(rows[i]);
        }
        form.add(table, gc);
        card.add(form, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(error, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        RoundButton back = RoundButton.secondary("Back");
        back.setThemeIcon("back", 24);
        start.setIcon(Theme.assetIcon("pawn"));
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
        card.add(south, BorderLayout.SOUTH);
        card.setPreferredSize(new Dimension(680, 620));
        add(card);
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
            colors.get(i).addActionListener(e -> updateStart());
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

    @Override
    protected void paintComponent(java.awt.Graphics graphics) {
        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
        Theme.paintTabletop(g, this);
        g.dispose();
    }

    private static JPanel row(Component name, Component color, Component bot) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 10);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        name.setPreferredSize(new Dimension(260, 32));
        p.add(name, c);
        c.weightx = 0;
        color.setPreferredSize(new Dimension(150, 32));
        p.add(color, c);
        bot.setPreferredSize(new Dimension(80, 32));
        p.add(bot, c);
        return p;
    }

    private void updateRows() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            boolean on = i < n;
            names[i].setEnabled(on);
            colors.get(i).setEnabled(on);
            computer[i].setEnabled(on);
        }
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
                        g.setColor(Theme.color(pc));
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

