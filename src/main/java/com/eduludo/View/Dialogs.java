package com.eduludo.View;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.Piece;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.List;

/** Small dialogs used during the game: opponent choice, game over, rules, errors. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void error(Component parent, String message) {
        message(parent, "EduLudo", message, false);
    }

    public static void info(Component parent, String title, String message) {
        message(parent, title, message, false);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return message(parent, title, message, true);
    }

    /**
     * SRS FR-9.4: the finished game could not be written to the history. Returns true for "Retry", false for
     * "Keep for later" (also when the dialog is closed, so the result is never lost).
     */
    public static boolean retryHistory(Component parent, String reason) {
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Game history", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JTextArea body = new JTextArea("The result of this game could not be written to the history:\n" + reason
                + "\n\nRetry now, or keep the result for later: it is written automatically the next time the "
                + "game starts or another game ends.");
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(Theme.BODY);
        body.setForeground(Theme.TEXT);
        body.setRows(5);
        root.add(body, BorderLayout.CENTER);
        boolean[] retry = {false};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        actions.setOpaque(false);
        RoundButton later = RoundButton.secondary("Keep for later");
        later.addActionListener(e -> dialog.dispose());
        RoundButton again = RoundButton.primary("Retry");
        again.addActionListener(e -> {
            retry[0] = true;
            dialog.dispose();
        });
        actions.add(later);
        actions.add(again);
        dialog.getRootPane().setDefaultButton(again);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(560, 270);
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
        return retry[0];
    }

    /**
     * SRS FR-11.3: the saved games, newest first, with Resume and Delete. A save that cannot be loaded is shown as
     * "Cannot be loaded" and can only be deleted.
     */
    public static Prompter.SaveChoice chooseSave(Component parent, List<String> rows, List<Boolean> loadable) {
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Resume saved game", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
        root.add(Theme.label("Saved games, newest first", Theme.BODY_BOLD, Theme.TEXT), BorderLayout.NORTH);
        javax.swing.JList<String> list = new javax.swing.JList<>(rows.toArray(new String[0]));
        list.setName("saves");
        list.setFont(Theme.BODY);
        list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
        root.add(new javax.swing.JScrollPane(list), BorderLayout.CENTER);
        Prompter.SaveChoice[] choice = {null};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        actions.setOpaque(false);
        RoundButton cancel = RoundButton.secondary("Cancel");
        cancel.addActionListener(e -> dialog.dispose());
        RoundButton delete = RoundButton.danger("Delete");
        delete.addActionListener(e -> {
            choice[0] = new Prompter.SaveChoice(list.getSelectedIndex(), true);
            dialog.dispose();
        });
        RoundButton resume = RoundButton.primary("Resume");
        resume.addActionListener(e -> {
            choice[0] = new Prompter.SaveChoice(list.getSelectedIndex(), false);
            dialog.dispose();
        });
        list.addListSelectionListener(e -> {
            int i = list.getSelectedIndex();
            resume.setEnabled(i >= 0 && loadable.get(i));
            delete.setEnabled(i >= 0);
        });
        resume.setEnabled(!rows.isEmpty() && loadable.get(0));
        actions.add(cancel);
        actions.add(delete);
        actions.add(resume);
        dialog.getRootPane().setDefaultButton(resume);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(640, 400);
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
        return choice[0];
    }

    /** What the player chose when leaving a game that is still running. */
    public enum LeaveChoice { SAVE_AND_QUIT, QUIT_WITHOUT_SAVING, CANCEL }

    /**
     * Asks what to do with a running game. "Save and quit" is only offered when {@code canSave} is true
     * (a game can be saved between turns); otherwise the text explains why.
     */
    public static LeaveChoice leaveGame(Component parent, String title, boolean canSave) {
        String text = canSave
                ? "Do you want to save this game? You can continue it later with \"Resume saved game\" "
                        + "on the main menu.\n\nA game that is not saved is not kept in the history."
                : "A game can only be saved between turns, before the dice are rolled.\n\n"
                        + "Quit without saving? This game is not kept in the history.";
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JTextArea body = new JTextArea(text);
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(Theme.BODY);
        body.setForeground(Theme.TEXT);
        body.setRows(4);
        root.add(body, BorderLayout.CENTER);

        LeaveChoice[] choice = {LeaveChoice.CANCEL};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        actions.setOpaque(false);
        RoundButton cancel = RoundButton.secondary("Cancel");
        cancel.addActionListener(e -> dialog.dispose());
        RoundButton quit = RoundButton.danger(canSave ? "Quit without saving" : "Quit");
        quit.addActionListener(e -> {
            choice[0] = LeaveChoice.QUIT_WITHOUT_SAVING;
            dialog.dispose();
        });
        actions.add(cancel);
        actions.add(quit);
        if (canSave) {
            RoundButton save = RoundButton.primary("Save and quit");
            save.setIcon(Theme.assetIcon("history"));
            save.addActionListener(e -> {
                choice[0] = LeaveChoice.SAVE_AND_QUIT;
                dialog.dispose();
            });
            actions.add(save);
            dialog.getRootPane().setDefaultButton(save);
        } else {
            dialog.getRootPane().setDefaultButton(cancel);
        }
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(560, 250);
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
        return choice[0];
    }

    /**
     * The pause window (SRS 3.1.1, F11). The game stands still while it is open.
     *
     * @return true if the player chose "Save and exit", false to continue the game
     */
    public static boolean paused(Component parent, boolean canSave) {
        String text = canSave
                ? "The game is paused. The play time and the computer players wait until you continue.\n\n"
                        + "\"Save and exit\" keeps the game for \"Resume saved game\" on the main menu."
                : "The game is paused. The play time and the computer players wait until you continue.\n\n"
                        + "A game can be saved only between turns, before the dice are rolled.";
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, "Game paused", JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setName("pauseDialog");
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JTextArea body = new JTextArea(text);
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(Theme.BODY);
        body.setForeground(Theme.TEXT);
        body.setRows(4);
        root.add(body, BorderLayout.CENTER);
        boolean[] saveAndExit = {false};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        actions.setOpaque(false);
        if (canSave) {
            RoundButton save = RoundButton.secondary("Save and exit");
            save.setName("saveAndExit");
            save.addActionListener(e -> {
                saveAndExit[0] = true;
                dialog.dispose();
            });
            actions.add(save);
        }
        RoundButton resume = RoundButton.primary("Continue");
        resume.setName("continue");
        resume.addActionListener(e -> dialog.dispose());
        actions.add(resume);
        dialog.getRootPane().setDefaultButton(resume);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(560, 240);
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
        return saveAndExit[0];
    }

    /** A custom themed message/confirmation window avoids platform-native white-on-white buttons. */
    private static boolean message(Component parent, String title, String text, boolean confirmation) {
        Window owner = Theme.windowOf(parent);
        JDialog dialog = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JTextArea body = new JTextArea(text);
        body.setEditable(false);
        body.setFocusable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setOpaque(false);
        body.setFont(Theme.BODY);
        body.setForeground(Theme.TEXT);
        int lines = Math.max(2, Math.min(8, text.split("\\R", -1).length + 1));
        body.setRows(lines);
        root.add(body, BorderLayout.CENTER);

        boolean[] accepted = {false};
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_8, 0));
        actions.setOpaque(false);
        RoundButton primary = RoundButton.primary(confirmation ? "Yes" : "OK");
        primary.addActionListener(e -> {
            accepted[0] = true;
            dialog.dispose();
        });
        if (confirmation) {
            RoundButton cancel = RoundButton.secondary("No");
            cancel.addActionListener(e -> dialog.dispose());
            actions.add(cancel);
            dialog.getRootPane().setDefaultButton(cancel);
        }
        actions.add(primary);
        root.add(actions, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.setSize(460, Math.min(360, 150 + lines * 24));
        dialog.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, dialog);
        return accepted[0];
    }

    /** Surprise "sabotage": the player picks which opponent piece moves back. Returns the index in the list. */
    public static int chooseOpponentPiece(Component parent, List<Piece> candidates, int finishIndex) {
        Window owner = Theme.windowOf(parent);
        JDialog d = new JDialog(owner, "Surprise - choose an opponent piece", JDialog.ModalityType.APPLICATION_MODAL);
        d.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        int[] chosen = {0};
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        root.add(Theme.label("<html>Choose an opponent's piece.<br>A normal die is rolled and that piece moves back "
                + "half of the result.</html>", Theme.BODY, Theme.TEXT), BorderLayout.NORTH);
        JPanel list = new JPanel(new GridLayout(0, 1, 0, 6));
        list.setOpaque(false);
        for (int i = 0; i < candidates.size(); i++) {
            Piece p = candidates.get(i);
            int idx = i;
            RoundButton b = new RoundButton(p.owner().name() + " - piece " + p.number() + "  (square " + (p.position() + 1)
                    + " of " + (finishIndex + 1) + ")", Theme.color(p.owner().color()),
                    Theme.contrastText(Theme.color(p.owner().color())));
            b.addActionListener(e -> {
                chosen[0] = idx;
                d.dispose();
            });
            list.add(b);
        }
        root.add(new JScrollPane(list) {
            private static final long serialVersionUID = 1L;
            {
                setBorder(null);
                getViewport().setOpaque(false);
                setOpaque(false);
            }
        }, BorderLayout.CENTER);
        d.setContentPane(root);
        d.setSize(460, Math.min(520, 150 + candidates.size() * 48));
        d.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, d);
        return chosen[0];
    }

    /** Final ranking. Returns true if the players want a rematch with the same settings. */
    public static boolean gameOver(Component parent, GameRecord record) {
        return gameOver(parent, record, "Saved to the game history");
    }

    /**
     * Final ranking with the real outcome of writing the history (SRS FR-8.3: "whether the result was saved").
     * Returns true if the players want a rematch with the same settings.
     */
    public static boolean gameOver(Component parent, GameRecord record, String historyNote) {
        Window owner = Theme.windowOf(parent);
        JDialog d = new JDialog(owner, "Game over", JDialog.ModalityType.APPLICATION_MODAL);
        boolean[] again = {false};
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout(0, 14));
        root.setBorder(BorderFactory.createEmptyBorder(20, 26, 18, 26));
        JLabel title = Theme.centered(record.winnerName() + " wins!", Theme.HEADING, Theme.TEXT);
        root.add(title, BorderLayout.NORTH);
        JPanel rows = new JPanel(new GridLayout(0, 1, 0, 6));
        rows.setOpaque(false);
        String[] medals = {"1st", "2nd", "3rd", "4th"};
        for (GameRecord.RankedPlayer p : record.ranking()) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setBackground(Theme.playerRow(p.color()));
            row.putClientProperty("eduLudo.playerRow", p.color());
            row.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            JLabel place = Theme.label(medals[p.place() - 1], Theme.BODY_BOLD, Theme.playerAccent(p.color()));
            place.putClientProperty("eduLudo.playerAccent", p.color());
            row.add(place, BorderLayout.WEST);
            row.add(Theme.label(p.name() + (p.computer() ? "  (computer)" : ""), Theme.BODY_BOLD, Theme.TEXT), BorderLayout.CENTER);
            JLabel colorName = Theme.label(p.color().displayName(), Theme.SMALL, Theme.playerAccent(p.color()));
            colorName.putClientProperty("eduLudo.playerAccent", p.color());
            row.add(colorName, BorderLayout.EAST);
            rows.add(row);
        }
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        Celebration.Podium podium = new Celebration.Podium(record.ranking());
        center.add(podium, BorderLayout.NORTH);
        center.add(rows, BorderLayout.CENTER);
        JPanel facts = new JPanel(new GridLayout(0, 1, 0, 2));
        facts.setOpaque(false);
        facts.add(Theme.centered("Level: " + record.difficulty().displayName() + "     Time: " + record.formattedDuration(),
                Theme.SMALL, Theme.MUTED));
        JLabel note = Theme.centered(historyNote, Theme.SMALL, Theme.MUTED);
        note.setName("historyNote");
        facts.add(note);
        center.add(facts, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.setOpaque(false);
        RoundButton menu = RoundButton.secondary("Main menu");
        RoundButton rematch = RoundButton.primary("Play again");
        menu.addActionListener(e -> d.dispose());
        rematch.addActionListener(e -> {
            again[0] = true;
            d.dispose();
        });
        buttons.add(menu);
        buttons.add(rematch);
        root.add(buttons, BorderLayout.SOUTH);
        d.setContentPane(root);
        int height = 540 + record.ranking().size() * 44;
        java.awt.Rectangle screen = d.getGraphicsConfiguration() == null ? new java.awt.Rectangle(1280, 800)
                : d.getGraphicsConfiguration().getBounds();
        if (height > screen.height - 60) { // a small screen: a lower podium
            podium.setPreferredSize(new Dimension(680, Math.max(120, 270 - (height - screen.height + 60))));
            height = screen.height - 60;
        }
        d.setSize(Math.max(740, note.getPreferredSize().width + 90), height);
        d.setLocationRelativeTo(owner);
        Celebration.Confetti confetti = new Celebration.Confetti();
        d.setGlassPane(confetti);
        confetti.setVisible(true);
        Sounds.play(Sounds.Effect.WIN);
        Theme.showDimmed(owner, d);
        return again[0];
    }

    /** The game rules and square legend. */
    public static void rules(Component parent) {
        Window owner = Theme.windowOf(parent);
        JDialog d = new JDialog(owner, "How to play", JDialog.ModalityType.APPLICATION_MODAL);
        JEditorPane html = new JEditorPane("text/html", rulesHtml());
        html.putClientProperty("eduLudo.rulesHtml", Boolean.TRUE);
        html.setEditable(false);
        html.setCaretPosition(0);
        html.setBackground(Theme.PANEL);
        html.setForeground(Theme.TEXT);
        html.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JScrollPane scroll = new JScrollPane(html);
        scroll.setBackground(Theme.PANEL);
        scroll.getViewport().setBackground(Theme.PANEL);
        scroll.setBorder(null);
        Theme.CardPanel root = new Theme.CardPanel(new BorderLayout());
        root.add(scroll, BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        RoundButton close = RoundButton.primary("Close");
        close.addActionListener(e -> d.dispose());
        south.add(close);
        root.add(south, BorderLayout.SOUTH);
        d.setContentPane(root);
        d.setSize(new Dimension(720, 640));
        d.setLocationRelativeTo(owner);
        Theme.showDimmed(owner, d);
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    static String rulesHtml() {
        return "<html><body style='font-family:sans-serif;font-size:11px;color:" + hex(Theme.TEXT)
                + ";background-color:" + hex(Theme.PANEL) + "'>"
                + "<h2>EduLudo - learn while you play</h2>"
                + "<p>2 to 4 players, 4 pieces each. Bring all four pieces from your castle around the board and into the "
                + "finish in the centre. The game ends when all players except one have finished; the finishing order is saved.</p>"
                + "<h3>Turn</h3><ul>"
                + "<li>Roll the dice, then click one of your highlighted pieces.</li>"
                + "<li>A piece leaves the castle only with a <b>6</b> on the normal die (it goes to your <b>#</b> start square).</li>"
                + "<li>A <b>6</b> gives you another roll. The <b>third 6 in a row</b> is cancelled and the turn passes.</li>"
                + "<li>The finish needs an <b>exact</b> roll: on the home path a piece moves only with a roll equal to "
                + "or smaller than its distance to the finish. If no piece can move, the turn passes.</li>"
                + "<li>When a question or surprise moves your piece, the square it reaches counts too "
                + "(capture, question or surprise).</li></ul>"
                + "<h3>Capture and blocks</h3><ul>"
                + "<li>Landing on a single opponent piece on an unprotected square sends it back to its castle.</li>"
                + "<li>Two pieces of the same colour on one square form a <b>Double Block</b>: opponents can't land on it "
                + "or pass it. Move one of the pieces to break the block.</li>"
                + "<li>A piece whose way is blocked may still move: it stops just before the opponent's block.</li></ul>"
                + "<h3>Squares</h3><ul>"
                + "<li><b>Star</b> - safe square, pieces here can't be captured.</li>"
                + "<li><b>#</b> - start square of a colour (protected).</li>"
                + "<li><b>Arrow</b> - in your colour, your piece turns onto the next inner track (or into your home path).</li>"
                + "<li><b>Home path</b> - your coloured squares to the finish (protected).</li>"
                + "<li><b style='color:" + hex(Theme.textColor(com.eduludo.Model.QuestionLevel.EASY)) + "'>?</b> easy, "
                + "<b style='color:" + hex(Theme.textColor(com.eduludo.Model.QuestionLevel.MEDIUM)) + "'>?</b> medium, "
                + "<b style='color:" + hex(Theme.textColor(com.eduludo.Model.QuestionLevel.HARD)) + "'>?</b> hard question: "
                + "right answer +1 / +2 / +3 squares, wrong answer -1 / -2 / -3 (never behind your # square). "
                + "Not protected.</li>"
                + "<li><b style='color:" + hex(Theme.SURPRISE) + "'>Gift</b> - surprise (protected): 10% rocket to the finish, "
                + "10% you choose an opponent piece and it moves back half a normal die roll (rounded up), "
                + "10% back to the castle, 30% back 3 squares, 30% lose your next turn, "
                + "10% bonus roll with the normal and UltraBoost dice (it does not count toward the three 6s).</li></ul>"
                + "<h3>Extras</h3><ul>"
                + "<li><b>50:50</b> - once per game every person may remove two wrong answers from a question.</li>"
                + "<li><b>Question timer</b> - if it is switched on, a question not answered in time counts as wrong. "
                + "Both are chosen on the setup screen.</li>"
                + "<li><b>Why?</b> - after an answer the game explains the correct one. The <b>Learning report</b> on the "
                + "main menu shows which course topics to practise.</li>"
                + "<li><b>Ctrl+M</b> switches the sound off or on, <b>Ctrl+D</b> the dark mode.</li></ul>"
                + "<h3>Levels</h3><ul>"
                + "<li><b>" + Difficulty.EASY.displayName() + "</b> - 52-square track. 4 safe squares, 4 arrows. Normal die.</li>"
                + "<li><b>" + Difficulty.MEDIUM.displayName() + "</b> - plus a 64-square outer ring. 8 safe, 8 arrows, "
                + "6 question and 2 surprise squares. Normal die + <b>Boost</b> die (1-3): steps = normal x (Boost - 1).</li>"
                + "<li><b>" + Difficulty.HARD.displayName() + "</b> - plus a 72-square ring. 12 safe, 12 arrows, 9 question "
                + "and 3 surprise squares. Normal die + <b>UltraBoost</b> die (1-6): steps = normal x (UltraBoost - 1).</li>"
                + "<li>With a 6 you may bring a piece out (the multiplier is ignored) <i>or</i> move a piece on the board "
                + "by the multiplied value. A Boost of 1 means x0: no piece on the board moves.</li>"
                + "<li>On your home path only the normal die counts (the multiplier is not used).</li>"
                + "<li>Safe, question and surprise squares are placed at random at the start of every game.</li></ul>"
                + "</body></html>";
    }
}

