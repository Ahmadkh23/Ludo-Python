package com.eduludo.View;

import com.eduludo.Model.Game;
import com.eduludo.Model.GameEvent;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.Phase;
import com.eduludo.Model.Piece;
import com.eduludo.Model.Player;
import com.eduludo.Model.Question;
import com.eduludo.Model.dice.DiceRoll;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.Element;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * The game screen (View): the board on the left; on the right the current player, timer, dice, Roll button,
 * players and the game log. It shows the model and passes user actions to the controller through {@link Actions}.
 */
public final class GamePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** What the user can do on this screen; implemented by the GameController. */
    public interface Actions {
        void roll();

        void pieceClicked(Piece piece);

        void quit();

        void showRules();

        /** Pauses the game (SRS 3.1.1, F11): continue, or save and exit. */
        default void pause() {
        }
    }

    private final BoardCanvas board = new BoardCanvas();
    private final DiceView dice = new DiceView();
    private final JLabel turnLabel = Theme.label(" ", Theme.HEADING, Theme.TEXT);
    private final JLabel hintLabel = Theme.label(" ", Theme.BODY, Theme.MUTED);
    private final JLabel timerLabel = Theme.label("00:00", Theme.MONO, Theme.TEXT);
    private final JLabel levelLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.MUTED);
    private final JLabel rollLabel = Theme.centered(" ", Theme.BODY_BOLD, Theme.TEXT);
    private final RoundButton rollButton = RoundButton.primary("Roll dice");
    private final ThemeToggle darkModeToggle = new ThemeToggle();
    private final BorderLayout sidebarLayout = new BorderLayout(0, Theme.SPACE_12);
    private final Theme.CardPanel sidebar = new Theme.CardPanel(sidebarLayout);
    private final JPanel controls;
    private final JPanel playersPanel = new JPanel(new GridLayout(0, 1, 0, Theme.SPACE_12));
    private final Theme.CardPanel turnCard = new Theme.CardPanel(new BorderLayout(12, 0));
    private final Theme.CardPanel diceCard = new Theme.CardPanel(new BorderLayout());
    private final Theme.CardPanel logCard = new Theme.CardPanel(new BorderLayout());
    private final JPanel turnAccent = new JPanel();
    private final JTextPane log = new JTextPane();
    private final Timer clock;
    private transient Game game;
    private transient Actions actions;
    private transient java.util.function.Function<Question, String> explainer = q -> null;
    private boolean rollAllowed;
    private transient java.awt.image.BufferedImage floor;
    private transient List<Object> floorKey;
    private boolean noLegalMove;
    private boolean rollAwaitingResolution;
    private final Timer noMovesStatusTimer;

    public GamePanel() {
        super(new GridBagLayout());
        setOpaque(false);

        // The sidebar uses a fixed compact stack; only the game log scrolls internally.
        sidebar.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_12, Theme.SPACE_12,
                Theme.SPACE_12, Theme.SPACE_12));
        sidebar.setPreferredSize(new Dimension(Theme.SIDEBAR_WIDTH, 10));
        JPanel side = new JPanel(new GridBagLayout());
        side.setOpaque(false);
        controls = side;

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(levelLabel, BorderLayout.CENTER);
        JPanel timeAndSound = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
        timeAndSound.setOpaque(false);
        timeAndSound.add(timerLabel, BorderLayout.CENTER);
        timeAndSound.add(new SoundToggle(), BorderLayout.EAST);
        top.add(timeAndSound, BorderLayout.EAST);
        addRow(side, top, 0);
        turnAccent.setPreferredSize(new Dimension(Theme.ACTIVE_ACCENT_WIDTH, 1));
        JPanel turnText = new JPanel(new GridLayout(0, 1, 0, 0));
        turnText.setOpaque(false);
        turnText.add(turnLabel);
        turnText.add(hintLabel);
        turnCard.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_8, Theme.SPACE_16,
                Theme.SPACE_8, Theme.SPACE_16));
        turnCard.add(turnAccent, BorderLayout.WEST);
        turnCard.add(turnText, BorderLayout.CENTER);
        addRow(side, turnCard, Theme.SPACE_12);
        diceCard.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_8, Theme.SPACE_12,
                Theme.SPACE_8, Theme.SPACE_12));
        diceCard.add(dice, BorderLayout.CENTER);
        diceCard.add(rollLabel, BorderLayout.SOUTH);
        addRow(side, diceCard, Theme.SPACE_12);
        rollButton.setBase(Theme.ACCENT_GOLD);
        rollButton.setTextColor(Theme.TEXT_ON_LIGHT);
        rollButton.setFont(Theme.SUBHEADING.deriveFont(18f));
        rollButton.setPreferredSize(new Dimension(0, 48));
        rollButton.addActionListener(e -> {
            if (actions != null && rollAllowed) {
                actions.roll();
            }
        });
        addRow(side, rollButton, Theme.SPACE_12);
        addRow(side, Theme.label("Players", Theme.SMALL, Theme.MUTED), Theme.SPACE_12);
        playersPanel.setOpaque(false);
        addRow(side, playersPanel, Theme.SPACE_12);
        addRow(side, Theme.label("Game log", Theme.SMALL, Theme.MUTED), Theme.SPACE_12);
        log.setEditable(false);
        log.setFont(Theme.SMALL);
        log.setBackground(Theme.PANEL);
        log.setForeground(Theme.TEXT);
        log.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_12, Theme.SPACE_8,
                Theme.SPACE_8, Theme.SPACE_8));
        JScrollPane logScroll = new JScrollPane(log);
        logScroll.setBackground(Theme.PANEL);
        logScroll.getViewport().setBackground(Theme.PANEL);
        logScroll.setBorder(null);
        logScroll.setViewportBorder(null);
        logScroll.setPreferredSize(new Dimension(300, 110));
        logScroll.setMinimumSize(new Dimension(120, 100));

        logCard.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_8, Theme.SPACE_12,
                Theme.SPACE_8, Theme.SPACE_12));
        logCard.setPreferredSize(new Dimension(300, 126));
        logCard.setMinimumSize(new Dimension(180, 116));
        logCard.add(logScroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
        bottom.setOpaque(false);
        JPanel buttonRow = new JPanel(new GridLayout(1, 3, Theme.SPACE_8, 0));
        buttonRow.setOpaque(false);
        RoundButton pause = RoundButton.secondary("Pause");
        pause.setName("pause");
        pause.setPreferredSize(new Dimension(0, 44));
        pause.addActionListener(e -> {
            if (actions != null) {
                actions.pause();
            }
        });
        RoundButton rules = RoundButton.secondary("Rules");
        RoundButton quit = RoundButton.danger("Quit game");
        rules.setPreferredSize(new Dimension(0, 44));
        quit.setPreferredSize(new Dimension(0, 44));
        rules.addActionListener(e -> {
            if (actions != null) {
                actions.showRules();
            }
        });
        quit.addActionListener(e -> {
            if (actions != null) {
                actions.quit();
            }
        });
        buttonRow.add(pause);
        buttonRow.add(rules);
        buttonRow.add(quit);
        // Icon-only here (tooltip and screen-reader name still say "Dark mode"), so Pause, Rules and Quit game fit.
        darkModeToggle.setText("");
        darkModeToggle.setPreferredSize(new Dimension(48, 44));
        bottom.add(darkModeToggle, BorderLayout.WEST);
        bottom.add(buttonRow, BorderLayout.CENTER);
        sidebar.add(side, BorderLayout.NORTH);
        JPanel logSlot = new JPanel(new BorderLayout());
        logSlot.setOpaque(false);
        logSlot.add(logCard, BorderLayout.CENTER);
        sidebar.add(logSlot, BorderLayout.CENTER);
        sidebar.add(bottom, BorderLayout.SOUTH);
        GridBagConstraints boardConstraints = new GridBagConstraints();
        boardConstraints.gridx = 0;
        boardConstraints.gridy = 0;
        boardConstraints.anchor = GridBagConstraints.CENTER;
        add(board, boardConstraints);
        GridBagConstraints sidebarConstraints = new GridBagConstraints();
        sidebarConstraints.gridx = 1;
        sidebarConstraints.gridy = 0;
        sidebarConstraints.weighty = 1;
        sidebarConstraints.fill = GridBagConstraints.VERTICAL;
        sidebarConstraints.anchor = GridBagConstraints.CENTER;
        sidebarConstraints.insets = new Insets(Theme.SPACE_16, Theme.SPACE_8, Theme.SPACE_16, Theme.SPACE_16);
        add(sidebar, sidebarConstraints);

        board.setOnPieceClicked(p -> {
            if (actions != null) {
                actions.pieceClicked(p);
            }
        });
        clock = new Timer(500, e -> {
            if (game != null) {
                timerLabel.setText(GameRecord.formatSeconds(game.elapsedSeconds()));
            }
        });
        noMovesStatusTimer = new Timer(1500, e -> {
            noLegalMove = false;
            refresh();
        });
        noMovesStatusTimer.setRepeats(false);
    }

    @Override
    public void doLayout() {
        // the scene goes from edge to edge; what the board does not need makes the sidebar wider
        int margin = Theme.SPACE_8 + Theme.SPACE_16;
        int free = getWidth() - margin - BoardCanvas.widthFor(getWidth() - margin - Theme.SIDEBAR_WIDTH, getHeight());
        int sidebarWidth = Math.max(Theme.SIDEBAR_WIDTH, Math.min(460, free));
        sidebar.setPreferredSize(new Dimension(sidebarWidth, 10));
        board.setPreferredSize(new Dimension(Math.max(1, getWidth() - margin - sidebarWidth), Math.max(1, getHeight())));
        int gap = getHeight() < 680 ? Theme.SPACE_4 : getHeight() < 860 ? Theme.SPACE_8 : Theme.SPACE_12;
        int cardInset = getHeight() < 860 ? 7 : 10;
        sidebarLayout.setVgap(gap);
        sidebar.setBorder(BorderFactory.createEmptyBorder(gap + 2, 14, gap + 2, 14));
        playersPanel.setLayout(new GridLayout(0, 1, 0, gap));
        turnCard.setBorder(BorderFactory.createEmptyBorder(cardInset, Theme.SPACE_16, cardInset, Theme.SPACE_16));
        diceCard.setBorder(BorderFactory.createEmptyBorder(cardInset, Theme.SPACE_12, cardInset, Theme.SPACE_12));
        logCard.setBorder(BorderFactory.createEmptyBorder(cardInset, Theme.SPACE_12, cardInset, Theme.SPACE_12));
        for (Component component : playersPanel.getComponents()) {
            if (component instanceof Theme.CardPanel row) {
                row.setBorder(BorderFactory.createEmptyBorder(cardInset, Theme.SPACE_12, cardInset, Theme.SPACE_12));
            }
        }
        GridBagLayout sideLayout = (GridBagLayout) controls.getLayout();
        for (Component component : controls.getComponents()) {
            GridBagConstraints constraints = sideLayout.getConstraints(component);
            if (constraints.insets.top > 0) {
                constraints.insets.top = gap;
                sideLayout.setConstraints(component, constraints);
            }
        }
        controls.invalidate();
        super.doLayout();
    }

    /** Adds a full-width row below the previous one, with some space above it. */
    private static void addRow(JPanel side, Component c, int spaceAbove) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = GridBagConstraints.RELATIVE;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(spaceAbove, 0, 0, 0);
        side.add(c, gc);
    }

    @Override
    protected void paintComponent(java.awt.Graphics graphics) {
        java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
        if (game == null) {
            Theme.paintTabletop(g, this);
        } else {
            paintFloor(g);
        }
        g.dispose();
    }

    /** The floor of the board goes on behind the sidebar. */
    private void paintFloor(Graphics2D g) {
        double scale = Math.max(1, g.getTransform().getScaleX());
        List<Object> key = List.of(getWidth(), getHeight(), scale, board.getBounds(), game.difficulty(), Theme.isDarkMode());
        if (floor == null || !key.equals(floorKey)) {
            double[] place = board.scenePlace();
            floor = new java.awt.image.BufferedImage((int) Math.ceil(getWidth() * scale),
                    (int) Math.ceil(getHeight() * scale), java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D f = floor.createGraphics();
            f.scale(scale, scale);
            BoardCanvas.paintScene(f, BoardScene.empty(game.board()), board.getX() + place[0], board.getY() + place[1],
                    place[2], getWidth(), getHeight());
            f.dispose();
            floorKey = key;
        }
        g.drawImage(floor, java.awt.geom.AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
    }

    /** Connects the panel to a new game. */
    public void bind(Game game, Actions actions) {
        this.game = game;
        this.actions = actions;
        board.setGame(game);
        board.setInteractive(() -> game.phase() == Phase.CHOOSING_MOVE && !game.currentPlayer().isComputer());
        levelLabel.setText(game.difficulty().displayName() + " level");
        if (game.multiplierDie() != null) {
            dice.configure(game.multiplierDie().name(), game.multiplierDie().faces());
        } else {
            dice.configure(null, 0);
        }
        log.setText("");
        noLegalMove = false;
        rollAwaitingResolution = false;
        noMovesStatusTimer.stop();
        rollLabel.setText(" ");
        clock.start();
        refresh();
    }

    public void unbind() {
        clock.stop();
        noMovesStatusTimer.stop();
        board.setGame(null);
        game = null;
        actions = null;
    }

    public boolean isAnimating() {
        return board.isAnimating();
    }

    public void setRollAllowed(boolean allowed) {
        this.rollAllowed = allowed;
        syncRollEnabled();
    }

    /** Redraws everything from the current model state. */
    public void refresh() {
        if (game == null) {
            return;
        }
        Player current = game.currentPlayer();
        turnLabel.setText(current.name() + (current.isComputer() ? "  (computer)" : ""));
        turnLabel.setForeground(Theme.playerAccent(current.color()));
        turnLabel.setFont(Theme.HEADING);
        turnAccent.setBackground(Theme.playerAccent(current.color()));
        syncRollEnabled();
        hintLabel.setText(hint());
        rebuildPlayers();
        board.repaint();
    }

    /** Repaints view-only widgets after a live palette change. */
    void refreshTheme() {
        darkModeToggle.setSelected(Theme.isDarkMode());
        darkModeToggle.setText("Dark mode");
        if (game == null) return;
        refresh();
        StyledDocument doc = log.getStyledDocument();
        for (int i = 0; i < doc.getLength();) {
            Element element = doc.getCharacterElement(i);
            Color before = StyleConstants.getForeground(element.getAttributes());
            Color after = Theme.remapColor(before);
            if (before != after) {
                SimpleAttributeSet attributes = new SimpleAttributeSet();
                StyleConstants.setForeground(attributes, after);
                doc.setCharacterAttributes(i, Math.max(1, element.getEndOffset() - i), attributes, false);
            }
            i = Math.max(i + 1, element.getEndOffset());
        }
        repaint();
    }

    private String hint() {
        Player p = game.currentPlayer();
        if (p.isComputer() && game.phase() != Phase.GAME_OVER) {
            return "The computer is playing...";
        }
        return switch (game.phase()) {
            case WAITING_FOR_ROLL -> noLegalMove ? "No legal move - passing"
                    : rollAwaitingResolution ? "Choose a piece to move"
                    : game.isBonusRollActive() ? "Bonus roll with the UltraBoost die!" : "Roll the dice.";
            case CHOOSING_MOVE -> "Choose a piece to move";
            case ANSWERING_QUESTION -> "Answer the question.";
            case CHOOSING_OPPONENT -> "Choose an opponent piece.";
            case GAME_OVER -> "Game over.";
        };
    }

    private void syncRollEnabled() {
        boolean waitingForRoll = game != null && game.phase() == Phase.WAITING_FOR_ROLL
                && !game.currentPlayer().isComputer();
        rollButton.setEnabled(rollAllowed && waitingForRoll);
    }

    private void rebuildPlayers() {
        playersPanel.removeAll();
        for (Player p : game.players()) {
            boolean current = p == game.currentPlayer() && !game.isOver();
            Theme.CardPanel row = new Theme.CardPanel(new BorderLayout(Theme.SPACE_8, 0),
                    current ? Theme.playerRow(p.color()) : Theme.PANEL);
            row.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_8, Theme.SPACE_12,
                    Theme.SPACE_8, Theme.SPACE_12));
            JPanel strip = new JPanel();
            strip.setBackground(Theme.playerAccent(p.color()));
            strip.setPreferredSize(new Dimension(Theme.ACTIVE_ACCENT_WIDTH, 1));
            String name = p.name() + (p.isComputer() ? " (computer)" : "");
            JLabel player = Theme.label(name, current ? Theme.BODY_BOLD : Theme.BODY, Theme.TEXT);
            player.setFont(current ? Theme.BODY_BOLD : Theme.BODY);
            row.add(strip, BorderLayout.WEST);
            JPanel details = new JPanel(new BorderLayout(0, 3));
            details.setOpaque(false);
            JPanel labels = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
            labels.setOpaque(false);
            JPanel identity = new JPanel(new BorderLayout(Theme.SPACE_8, 0));
            identity.setOpaque(false);
            JLabel pawn = new JLabel(new javax.swing.ImageIcon(snake(p.color())));
            pawn.setPreferredSize(new Dimension(30, 26));
            identity.add(pawn, BorderLayout.WEST);
            identity.add(player, BorderLayout.CENTER);
            labels.add(identity, BorderLayout.CENTER);
            JLabel home = Theme.label(p.finishedPieces() + "/4 home", Theme.BODY_BOLD, Theme.MUTED);
            labels.add(home, BorderLayout.EAST);
            JPanel progress = new JPanel(new GridLayout(1, Player.PIECES_PER_PLAYER, Theme.SPACE_4, 0));
            progress.setOpaque(false);
            for (int piece = 0; piece < Player.PIECES_PER_PLAYER; piece++) {
                progress.add(new ProgressSegment(Theme.playerAccent(p.color()), piece < p.finishedPieces()));
            }
            progress.setPreferredSize(new Dimension(Theme.PLAYER_PROGRESS_WIDTH, Theme.PLAYER_PROGRESS_HEIGHT));
            details.add(labels, BorderLayout.CENTER);
            details.add(progress, BorderLayout.SOUTH);
            row.add(details, BorderLayout.CENTER);
            playersPanel.add(row);
        }
        playersPanel.revalidate();
        playersPanel.repaint();
    }

    /** The small snake in the player list; two pixels per unit, so it stays sharp with display scaling. */
    private static java.awt.Image snake(com.eduludo.Model.PlayerColor color) {
        return new java.awt.image.BaseMultiResolutionImage(SNAKES.computeIfAbsent(color, c -> new java.awt.Image[] {
            SnakePainter.image(c, 30), SnakePainter.image(c, 38), SnakePainter.image(c, 45), SnakePainter.image(c, 60)}));
    }

    private static final java.util.Map<com.eduludo.Model.PlayerColor, java.awt.Image[]> SNAKES =
            new java.util.EnumMap<>(com.eduludo.Model.PlayerColor.class);

    public void showRoll(DiceRoll roll) {
        dice.showRoll(roll);
        rollLabel.setText((roll.bonus() ? "Bonus: " : "") + roll.describe());
    }

    /** The sound of an event; answers of people sound in the question dialog, when they are submitted. */
    private static void playSound(GameEvent.Type type) {
        switch (type) {
            case ROLLED -> Sounds.play(Sounds.Effect.DICE);
            case ENTERED -> Sounds.play(Sounds.Effect.ENTER);
            case CAPTURED -> Sounds.play(Sounds.Effect.CAPTURE);
            case SURPRISE -> Sounds.play(Sounds.Effect.SURPRISE);
            case QUESTION_ASKED -> Sounds.play(Sounds.Effect.QUESTION);
            case PIECE_FINISHED -> Sounds.play(Sounds.Effect.HOME);
            default -> { }
        }
    }

    /** Adds a line to the game log, coloured by the kind of event. */
    public void log(GameEvent event) {
        playSound(event.type());
        board.comment(event.type(), game != null && game.lastRoll() != null && game.lastRoll().normal() == 6);
        if (event.type() == GameEvent.Type.NO_MOVES) {
            noLegalMove = true;
            rollAwaitingResolution = false;
            noMovesStatusTimer.restart();
        } else if (event.type() == GameEvent.Type.ROLLED) {
            noLegalMove = false;
            rollAwaitingResolution = true;
            noMovesStatusTimer.stop();
        } else if (rollAwaitingResolution) {
            switch (event.type()) {
                case THIRD_SIX, ENTERED, MOVED, TURN_CHANGED, GAME_OVER -> rollAwaitingResolution = false;
                default -> { }
            }
        }
        StyledDocument doc = log.getStyledDocument();
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        Color color = switch (event.type()) {
            case CAPTURED, THIRD_SIX -> Theme.DANGER;
            case PLAYER_FINISHED, GAME_OVER, PIECE_FINISHED -> Theme.SUCCESS;
            case SURPRISE, BONUS_ROLL, OPPONENT_MOVED -> Theme.SURPRISE;
            case QUESTION_ASKED, QUESTION_ANSWERED, HELP_USED -> Theme.textColor(com.eduludo.Model.QuestionLevel.MEDIUM);
            case TURN_CHANGED, GAME_STARTED -> Theme.TEXT; // readable in both modes
            default -> Theme.TEXT;
        };
        StyleConstants.setForeground(attrs, color);
        StyleConstants.setBold(attrs, event.type() == GameEvent.Type.TURN_CHANGED || event.type() == GameEvent.Type.GAME_OVER);
        try {
            doc.insertString(doc.getLength(), event.message() + "\n", attrs);
        } catch (BadLocationException ignored) {
            // cannot happen when appending at the end
        }
        log.setCaretPosition(doc.getLength());
    }

    /** Where the "Why?" text of a question comes from; null for a question without one. */
    public void setExplainer(java.util.function.Function<Question, String> explainer) {
        this.explainer = java.util.Objects.requireNonNull(explainer);
    }

    public int askQuestion(Question q, Player player) {
        Game shown = game;
        Piece asked = shown == null ? null : shown.pendingPiece();
        int answer = QuestionDialog.ask(this, q, player.name(), player.color(),
                right -> shown != null && shown.pendingQuestion() == q ? shown.squaresForAnswer(right) : q.level().steps(),
                new QuestionDialog.Extras(shown == null ? 0 : shown.questionSeconds(),
                        shown != null && shown.canUseFiftyFifty() ? shown::useFiftyFifty : null, explainer.apply(q)));
        board.answered(asked, q.isCorrect(answer));
        return answer;
    }

    public int chooseOpponentPiece(List<Piece> candidates) {
        return Dialogs.chooseOpponentPiece(this, candidates, game.board().finishIndex());
    }

    public boolean showGameOver(GameRecord record) {
        return showGameOver(record, "Saved to the game history");
    }

    /** Shows the final ranking and whether the result reached the history (SRS FR-8.3). */
    public boolean showGameOver(GameRecord record, String historyNote) {
        clock.stop();
        timerLabel.setText(record.formattedDuration());
        refresh();
        return Dialogs.gameOver(this, record, historyNote);
    }

    /** One rounded home-progress segment, drawn consistently across Swing look and feels. */
    private static final class ProgressSegment extends JComponent {
        private static final long serialVersionUID = 1L;
        private final Color playerColor;
        private final boolean filled;

        private ProgressSegment(Color playerColor, boolean filled) {
            this.playerColor = playerColor;
            this.filled = filled;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double h = Math.min(Theme.PLAYER_PROGRESS_HEIGHT, getHeight());
            double arc = h;
            RoundRectangle2D segment = new RoundRectangle2D.Double(0, 0, getWidth(), h, arc, arc);
            g.setColor(filled ? playerColor : Theme.PROGRESS_TRACK);
            g.fill(segment);
            g.dispose();
        }
    }
}

