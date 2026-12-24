package com.eduludo.View;

import com.eduludo.Model.Question;
import com.eduludo.Model.PlayerColor;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;

/**
 * Shows a multiple-choice question. The player must answer (the window can't be closed without an answer).
 * After the answer, the correct choice turns green (a wrong choice red) until the player presses Continue.
 */
public final class QuestionDialog extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final String[] LETTERS = {"A", "B", "C", "D"};

    private int chosen = -1;
    /** The answer the player has selected but not submitted yet, or -1. */
    private int selected = -1;
    private int secondsLeft;
    private javax.swing.Timer countdown;

    /**
     * The optional extras of the dialog.
     *
     * @param seconds     time to answer, 0 = no limit
     * @param fiftyFifty  removes two wrong answers and returns their indexes; null = no 50:50 available
     * @param explanation why the correct answer is correct, shown after answering; null = none
     */
    public record Extras(int seconds, java.util.function.Supplier<java.util.List<Integer>> fiftyFifty,
                         String explanation) {
        static final Extras NONE = new Extras(0, null, null);
    }

    QuestionDialog(Window owner, Question q, String playerName, PlayerColor playerColor,
                   java.util.function.Function<Boolean, Integer> squaresMoved) {
        this(owner, q, playerName, playerColor, squaresMoved, Extras.NONE);
    }

    QuestionDialog(Window owner, Question q, String playerName, PlayerColor playerColor,
                   java.util.function.Function<Boolean, Integer> squaresMoved, Extras extras) {
        super(owner, "Question for " + playerName, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        header.setOpaque(false);
        JLabel level = Theme.label("  " + q.level().displayName() + " question  ", Theme.BODY_BOLD,
                Theme.contrastText(Theme.color(q.level())));
        level.setOpaque(true);
        level.setBackground(Theme.color(q.level()));
        header.add(level);
        if (!q.topic().isEmpty()) {
            header.add(Theme.label(q.topic(), Theme.BODY, Theme.MUTED));
        }
        header.add(Box.createHorizontalStrut(10));
        JLabel stakes = Theme.label("Right: +" + q.level().steps() + "   Wrong: -" + q.level().steps(), Theme.SMALL, Theme.MUTED);
        header.add(stakes);
        JLabel who = Theme.label(playerName, Theme.BODY_BOLD, Theme.playerAccent(playerColor));
        who.putClientProperty("eduLudo.playerAccent", playerColor);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(header, BorderLayout.WEST);
        JLabel time = Theme.label(" ", Theme.SUBHEADING, Theme.TEXT);
        time.setName("questionTime");
        if (extras.seconds() > 0) {
            JPanel whoAndTime = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
            whoAndTime.setOpaque(false);
            whoAndTime.add(who);
            whoAndTime.add(time);
            top.add(whoAndTime, BorderLayout.EAST);
        } else {
            top.add(who, BorderLayout.EAST);
        }
        root.add(top, BorderLayout.NORTH);

        JTextArea text = new JTextArea(q.text());
        text.setFont(Theme.SUBHEADING);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setEditable(false);
        text.setFocusable(false);
        text.setOpaque(false);
        text.setForeground(Theme.TEXT);

        JPanel answers = new JPanel(new GridLayout(Question.OPTION_COUNT, 1, 0, 8));
        answers.setOpaque(false);
        RoundButton[] buttons = new RoundButton[Question.OPTION_COUNT];
        JLabel feedback = Theme.label(" ", Theme.SUBHEADING, Theme.TEXT);
        RoundButton cont = RoundButton.primary("Continue");
        cont.setName("continue");
        cont.setVisible(false);
        cont.addActionListener(e -> dispose());
        // SRS FR-5.3: an answer is first selected; Submit is enabled only then, and only one answer is accepted.
        RoundButton submit = RoundButton.primary("Submit");
        submit.setName("submit");
        submit.setEnabled(false);

        for (int i = 0; i < Question.OPTION_COUNT; i++) {
            int idx = i;
            RoundButton b = new RoundButton(LETTERS[i] + ".  " + q.options().get(i), Theme.SECONDARY_BUTTON, Theme.TEXT);
            b.setFont(Theme.BODY);
            b.setHorizontalAlignment(JLabel.LEFT);
            buttons[i] = b;
            b.setName("answer" + LETTERS[i]);
            b.addActionListener(e -> {
                if (chosen >= 0) {
                    return;
                }
                selected = idx;
                for (int j = 0; j < buttons.length; j++) {
                    if (!buttons[j].isEnabled()) {
                        continue; // removed by the 50:50
                    }
                    buttons[j].setBase(j == idx ? Theme.PRIMARY : Theme.SECONDARY_BUTTON);
                    buttons[j].setTextColor(j == idx ? Theme.WHITE : Theme.TEXT);
                }
                submit.setEnabled(true);
                getRootPane().setDefaultButton(submit);
            });
            answers.add(b);
        }
        RoundButton fifty = RoundButton.secondary("50:50");
        fifty.setName("fiftyFifty");
        fifty.setToolTipText("Remove two wrong answers (once per game)");
        fifty.setVisible(extras.fiftyFifty() != null);
        fifty.addActionListener(e -> {
            if (chosen >= 0 || !fifty.isEnabled()) {
                return;
            }
            fifty.setEnabled(false);
            for (int gone : extras.fiftyFifty().get()) {
                buttons[gone].setEnabled(false);
                buttons[gone].setBase(Theme.PANEL);
                buttons[gone].setTextColor(Theme.BORDER);
                if (selected == gone) {
                    selected = -1;
                    submit.setEnabled(false);
                }
            }
        });
        JTextArea why = new JTextArea(extras.explanation() == null ? "" : "Why?  " + extras.explanation());
        why.setName("explanation");
        why.setFont(Theme.BODY);
        why.setLineWrap(true);
        why.setWrapStyleWord(true);
        why.setEditable(false);
        why.setFocusable(false);
        why.setOpaque(false);
        why.setForeground(Theme.TEXT);
        why.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(12, 0, 0, 0),
                BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, Theme.PRIMARY),
                        BorderFactory.createEmptyBorder(4, 12, 4, 4))));
        why.setVisible(false);

        // idx is the submitted answer; when the time ran out without a choice it is a wrong one that nobody picked.
        java.util.function.BiConsumer<Integer, Boolean> finish = (answer, timeUp) -> {
                if (chosen >= 0) {
                    return;
                }
                int idx = answer;
                chosen = idx;
                stopCountdown();
                time.setText(" ");
                fifty.setVisible(false);
                submit.setVisible(false);
                for (int j = 0; j < buttons.length; j++) {
                    if (!buttons[j].isEnabled()) {
                        continue;
                    }
                    buttons[j].setBase(Theme.SECONDARY_BUTTON);
                    buttons[j].setTextColor(Theme.TEXT);
                    if (j == q.correctIndex()) {
                        buttons[j].setBase(Theme.SUCCESS);
                        buttons[j].setTextColor(Theme.WHITE);
                    } else if (j == idx && !timeUp) {
                        buttons[j].setBase(Theme.DANGER);
                        buttons[j].setTextColor(Theme.WHITE);
                    }
                }
                boolean right = q.isCorrect(idx);
                String result = feedbackText(right, squaresMoved.apply(right), q.options().get(q.correctIndex()));
                feedback.setText(timeUp ? "Time is up!  " + result : result);
                feedback.setToolTipText(feedback.getText());
                Sounds.play(right ? Sounds.Effect.CORRECT : Sounds.Effect.WRONG);
                feedback.setForeground(right ? Theme.SUCCESS : Theme.DANGER);
                cont.setVisible(true);
                cont.requestFocusInWindow();
                getRootPane().setDefaultButton(cont);
                if (extras.explanation() != null) {
                    why.setVisible(true);
                    why.setSize(Math.max(200, root.getWidth() - 60), Short.MAX_VALUE);
                    setSize(getWidth(), getHeight() + why.getPreferredSize().height);
                    revalidate();
                }
        };
        submit.addActionListener(e -> {
            if (selected >= 0) {
                finish.accept(selected, false);
            }
        });
        if (extras.seconds() > 0) {
            secondsLeft = extras.seconds();
            time.setText(clock(secondsLeft));
            countdown = new javax.swing.Timer(1000, e -> {
                secondsLeft--;
                time.setText(clock(secondsLeft));
                if (secondsLeft <= 5) {
                    time.setForeground(Theme.DANGER);
                    Sounds.play(Sounds.Effect.TICK);
                }
                if (secondsLeft <= 0) {
                    // a selected answer counts as submitted; without one the question is lost
                    finish.accept(selected >= 0 ? selected : (q.correctIndex() + 1) % Question.OPTION_COUNT, selected < 0);
                }
            });
            addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowOpened(java.awt.event.WindowEvent e) {
                    if (chosen < 0) {
                        countdown.start();
                    }
                }
            });
        }

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        answers.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(text);
        center.add(Box.createVerticalStrut(14));
        center.add(answers);
        why.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(why);
        root.add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(feedback, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(fifty);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(submit);
        actions.add(cont);
        bottom.add(actions, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);

        // the python and the snake of the player look at the question; on a small screen there is only the question
        java.awt.Rectangle screen = getGraphicsConfiguration() == null ? new java.awt.Rectangle(1280, 800)
                : getGraphicsConfiguration().getBounds();
        int sideWidth = screen.width >= 1100 ? SIDE : 0;
        JPanel all = new JPanel(new BorderLayout());
        all.setBackground(Theme.PANEL);
        if (sideWidth > 0) {
            all.add(new Side(playerColor), BorderLayout.WEST);
        }
        all.add(root, BorderLayout.CENTER);
        setContentPane(all);
        // Answer buttons draw their text on one line, so widen the dialog to fit the longest answer
        // (but never wider than the screen).
        int widest = 0;
        for (RoundButton b : buttons) {
            widest = Math.max(widest, b.getPreferredSize().width);
        }
        setSize(new Dimension(Math.min(Math.max(Math.max(640, top.getPreferredSize().width + 80), widest + 60) + sideWidth,
                screen.width - 80), 490));
        setMinimumSize(new Dimension(520 + sideWidth, 420));
        setLocationRelativeTo(owner);
    }

    /** Width of the picture beside the question. */
    private static final int SIDE = 322;

    /** The left part of the question scene, as high as the dialog. */
    private static final class Side extends javax.swing.JComponent {
        private static final long serialVersionUID = 1L;
        private final PlayerColor player;

        private Side(PlayerColor player) {
            this.player = player;
            setPreferredSize(new Dimension(SIDE, 100));
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
            // python, snake and die are in the part from 10 to 715 of 1920; it stands at the lower edge
            double k = Math.max(getWidth() / 705.0, getHeight() / 1080.0);
            BoardCanvas.paintScene(g, ScenePictures.of("question-" + player.name().toLowerCase(java.util.Locale.ROOT)),
                    getWidth() / 2.0 - 362 * k, getHeight() - 1080 * k, k, getWidth(), getHeight());
            g.dispose();
        }
    }

    private static String clock(int seconds) {
        return String.format("%d:%02d", Math.max(0, seconds) / 60, Math.max(0, seconds) % 60);
    }

    private void stopCountdown() {
        if (countdown != null) {
            countdown.stop();
        }
    }

    @Override
    public void dispose() {
        stopCountdown();
        super.dispose();
    }

    /**
     * The result line (SRS FR-5.3): correct or not, the correct answer and the move that really follows
     * ({@code moved} can be less than the question's value, for example in front of a block or at the start square).
     */
    static String feedbackText(boolean right, int moved, String correctAnswer) {
        String move = moved == 0 ? "The piece cannot move." : "The piece moves " + moved + (moved == 1 ? " square" : " squares")
                + (right ? " forward." : " back.");
        return right ? "Correct!  " + move : "Wrong (answer: " + correctAnswer + ").  " + move;
    }

    /** Shows the question and returns the chosen answer index (0-3); the move shown is the question's value. */
    public static int ask(Component parent, Question question, String playerName, PlayerColor playerColor) {
        return ask(parent, question, playerName, playerColor, right -> question.level().steps());
    }

    /**
     * Shows the question and returns the chosen answer index (0-3).
     *
     * @param squaresMoved how far the piece really moves for a right (true) or wrong (false) answer
     */
    public static int ask(Component parent, Question question, String playerName, PlayerColor playerColor,
                          java.util.function.Function<Boolean, Integer> squaresMoved) {
        return ask(parent, question, playerName, playerColor, squaresMoved, Extras.NONE);
    }

    /** As above, with a time limit, a 50:50 and an explanation. */
    public static int ask(Component parent, Question question, String playerName, PlayerColor playerColor,
                          java.util.function.Function<Boolean, Integer> squaresMoved, Extras extras) {
        Window owner = Theme.windowOf(parent);
        QuestionDialog d = new QuestionDialog(owner, question, playerName, playerColor, squaresMoved, extras);
        Theme.showDimmed(owner, d);
        return d.chosen;
    }

    /** Compatibility overload retained for existing visual previews and callers. */
    public static int ask(Component parent, Question question, String playerName, Color playerColor) {
        PlayerColor owner = PlayerColor.RED;
        for (PlayerColor candidate : PlayerColor.values()) {
            if (Theme.playerAccent(candidate).equals(playerColor) || Theme.color(candidate).equals(playerColor)) {
                owner = candidate;
                break;
            }
        }
        return ask(parent, question, playerName, owner);
    }
}

