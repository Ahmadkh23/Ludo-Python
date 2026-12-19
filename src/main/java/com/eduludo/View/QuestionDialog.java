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

    QuestionDialog(Window owner, Question q, String playerName, PlayerColor playerColor,
                   java.util.function.Function<Boolean, Integer> squaresMoved) {
        super(owner, "Question for " + playerName, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        header.setOpaque(false);
        JLabel level = Theme.label("  " + q.level().displayName() + " question  ", Theme.BODY_BOLD, Theme.QUESTION_TAG_TEXT);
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
        top.add(who, BorderLayout.EAST);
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
                    buttons[j].setBase(j == idx ? Theme.PRIMARY : Theme.SECONDARY_BUTTON);
                    buttons[j].setTextColor(j == idx ? Theme.WHITE : Theme.TEXT);
                }
                submit.setEnabled(true);
                getRootPane().setDefaultButton(submit);
            });
            answers.add(b);
        }
        submit.addActionListener(e -> {
                if (chosen >= 0 || selected < 0) {
                    return;
                }
                int idx = selected;
                chosen = idx;
                submit.setVisible(false);
                for (int j = 0; j < buttons.length; j++) {
                    buttons[j].setBase(Theme.SECONDARY_BUTTON);
                    buttons[j].setTextColor(Theme.TEXT);
                    if (j == q.correctIndex()) {
                        buttons[j].setBase(Theme.SUCCESS);
                        buttons[j].setTextColor(Theme.WHITE);
                    } else if (j == idx) {
                        buttons[j].setBase(Theme.DANGER);
                        buttons[j].setTextColor(Theme.WHITE);
                    }
                }
                boolean right = q.isCorrect(idx);
                feedback.setText(feedbackText(right, squaresMoved.apply(right), q.options().get(q.correctIndex())));
                feedback.setForeground(right ? Theme.SUCCESS : Theme.DANGER);
                cont.setVisible(true);
                cont.requestFocusInWindow();
                getRootPane().setDefaultButton(cont);
        });

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        answers.setAlignmentX(Component.LEFT_ALIGNMENT);
        center.add(text);
        center.add(Box.createVerticalStrut(14));
        center.add(answers);
        root.add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(feedback, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(submit);
        actions.add(cont);
        bottom.add(actions, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);

        setContentPane(root);
        // Answer buttons draw their text on one line, so widen the dialog to fit the longest answer
        // (but never wider than the screen).
        int widest = 0;
        for (RoundButton b : buttons) {
            widest = Math.max(widest, b.getPreferredSize().width);
        }
        int screenWidth = getGraphicsConfiguration() != null ? getGraphicsConfiguration().getBounds().width : 1280;
        setSize(new Dimension(Math.min(Math.max(640, widest + 60), screenWidth - 80), 470));
        setMinimumSize(new Dimension(520, 420));
        setLocationRelativeTo(owner);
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
        Window owner = Theme.windowOf(parent);
        QuestionDialog d = new QuestionDialog(owner, question, playerName, playerColor, squaresMoved);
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

