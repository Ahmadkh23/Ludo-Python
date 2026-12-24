package com.eduludo.View;

import com.eduludo.Model.Question;

import java.awt.Component;
import java.util.List;
import java.util.function.Function;

/**
 * The dialogs a controller can open. {@link #SWING} shows the real themed dialogs; tests pass their own
 * implementation that answers automatically, so the controllers can be tested without a screen.
 */
public interface Prompter {

    void error(Component parent, String message);

    void info(Component parent, String title, String message);

    boolean confirm(Component parent, String title, String message);

    void rules(Component parent);

    /** Asks for the admin password (or to create it); see {@link LoginDialog#show}. */
    boolean login(Component parent, boolean create, Function<char[][], String> attempt);

    /** Returns the new or edited question, or null if the admin cancelled. */
    Question editQuestion(Component parent, Question existing);

    /** Returns {current, new, repeated} passwords, or null if the admin cancelled. */
    char[][] changePassword(Component parent);

    /** What the player chose in the list of saved games (SRS FR-11.3). */
    record SaveChoice(int index, boolean delete) {
    }

    /**
     * Shows the saved games, newest first; rows that cannot be loaded can only be deleted.
     *
     * @return the chosen row and action, or null if the player cancelled
     */
    default SaveChoice chooseSave(Component parent, List<String> rows, List<Boolean> loadable) {
        return null;
    }

    /** Opens the player profiles (SRS FR-12.1). */
    default void profiles(Component parent, ProfilesPanel.Actions actions) {
    }

    /** The real Swing dialogs. */
    Prompter SWING = new Prompter() {
        @Override
        public void error(Component parent, String message) {
            Dialogs.error(parent, message);
        }

        @Override
        public void info(Component parent, String title, String message) {
            Dialogs.info(parent, title, message);
        }

        @Override
        public boolean confirm(Component parent, String title, String message) {
            return Dialogs.confirm(parent, title, message);
        }

        @Override
        public void rules(Component parent) {
            Dialogs.rules(parent);
        }

        @Override
        public boolean login(Component parent, boolean create, Function<char[][], String> attempt) {
            return LoginDialog.show(parent, create, attempt);
        }

        @Override
        public Question editQuestion(Component parent, Question existing) {
            return QuestionEditorDialog.edit(parent, existing);
        }

        @Override
        public char[][] changePassword(Component parent) {
            return ChangePasswordDialog.ask(parent);
        }

        @Override
        public void profiles(Component parent, ProfilesPanel.Actions actions) {
            ProfilesPanel.showDialog(parent, actions);
        }

        @Override
        public SaveChoice chooseSave(Component parent, List<String> rows, List<Boolean> loadable) {
            return Dialogs.chooseSave(parent, rows, loadable);
        }
    };
}
