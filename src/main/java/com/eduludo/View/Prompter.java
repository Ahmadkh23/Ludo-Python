package com.eduludo.View;

import com.eduludo.Model.Question;

import java.awt.Component;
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
    };
}
