package com.eduludo.Controller;

import com.eduludo.Model.Question;
import com.eduludo.security.AdminSession;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.service.command.AddQuestionCommand;
import com.eduludo.service.command.CommandHistory;
import com.eduludo.service.command.DeleteQuestionCommand;
import com.eduludo.service.command.EditQuestionCommand;
import com.eduludo.service.command.QuestionCommand;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.AppWindow;
import com.eduludo.View.MainFrame;
import com.eduludo.View.Prompter;

import java.util.Arrays;
import java.util.List;

/**
 * Controller of the question management wizard. Opening it requires the admin password (created on first use).
 * Every action goes through {@link QuestionService} with the current {@link AdminSession}; if the session has
 * expired the admin is sent back to the start screen.
 * <p>
 * Every change is made through a {@link QuestionCommand} run by a {@link CommandHistory} (Command pattern),
 * so the admin can undo and redo additions, edits and deletions while logged in.
 */
public final class AdminController implements AdminPanel.Actions {

    private final AuthService auth;
    private final QuestionService questions;
    private final AdminPanel panel;
    private final AppWindow frame;
    private final Prompter prompts;
    private final Runnable backToStart;
    private final CommandHistory changes = new CommandHistory();
    private AdminSession session;
    /** SRS FR-10.3: closes the wizard (and hides the answers) as soon as the session times out, without a click. */
    private final javax.swing.Timer idleWatch = new javax.swing.Timer(10_000, e -> checkIdle());

    public AdminController(AuthService auth, QuestionService questions, AdminPanel panel, AppWindow frame,
                           Runnable backToStart, Prompter prompts) {
        this.auth = auth;
        this.prompts = prompts;
        this.questions = questions;
        this.panel = panel;
        this.frame = frame;
        this.backToStart = backToStart;
        panel.setActions(this);
    }

    /** Asks for the password (or to create it) and opens the wizard. */
    public void open() {
        if (auth.isPasswordFileMissing()) {
            if (!prompts.confirm(frame.component(), "Admin password missing",
                    "The admin password file was deleted, but the question bank belongs to an admin.\n\n"
                            + "To set a new password, the questions must be reset to the original ones. The changed "
                            + "questions are kept in a backup file, but the game will not use them.\n\nReset the "
                            + "questions and set a new password?")) {
                return;
            }
            if (!guarded(questions::resetForNewAdmin)) {
                return;
            }
        }
        boolean create = !auth.isConfigured();
        boolean ok = prompts.login(frame.component(), create, input -> {
            try {
                if (create) {
                    if (!Arrays.equals(input[0], input[1])) {
                        return "The two passwords are different.";
                    }
                    auth.createAdmin(input[0]);
                }
                session = auth.login(input[0]);
                return null;
            } catch (SecurityException | IllegalArgumentException e) {
                return e.getMessage();
            }
        });
        if (ok && reload()) {
            frame.show(MainFrame.ADMIN);
            idleWatch.start();
        }
    }

    private boolean reload() {
        panel.setUndoRedo(changes.undoDescription(), changes.redoDescription());
        return guarded(() -> panel.setQuestions(questions.listAll(session)));
    }

    /** Runs a change through the command history and refreshes the list. */
    private void run(QuestionCommand command) {
        guarded(() -> changes.execute(command));
        if (session != null) { // still logged in (a refused session already closed the wizard)
            reload();
        }
    }

    /** Runs an admin action and shows a clear message if it is refused. */
    private boolean guarded(Runnable action) {
        try {
            action.run();
            return true;
        } catch (SecurityException e) {
            prompts.error(panel, e.getMessage() + "\nPlease log in again.");
            closeWizard();
        } catch (IllegalStateException | IllegalArgumentException e) {
            prompts.error(panel, e.getMessage());
        } catch (RuntimeException e) {
            prompts.error(panel, "The change could not be saved: " + e.getMessage());
        }
        return false;
    }

    @Override
    public void add() {
        Question q = prompts.editQuestion(panel, null);
        if (q != null) {
            run(new AddQuestionCommand(questions, () -> session, q));
        }
    }

    @Override
    public void edit(Question existing) {
        Question q = prompts.editQuestion(panel, existing);
        if (q != null) {
            run(new EditQuestionCommand(questions, () -> session, existing, q));
        }
    }

    @Override
    public void delete(Question q) {
        if (prompts.confirm(panel, "Delete question", "Delete question #" + q.id() + "?\n\n" + q.text())) {
            run(new DeleteQuestionCommand(questions, () -> session, q));
        }
    }

    @Override
    public void undo() {
        if (changes.canUndo()) {
            guarded(changes::undo);
            if (session != null) {
                reload();
            }
        }
    }

    @Override
    public void redo() {
        if (changes.canRedo()) {
            guarded(changes::redo);
            if (session != null) {
                reload();
            }
        }
    }

    @Override
    public void changePassword() {
        char[][] input = prompts.changePassword(panel);
        if (input == null) {
            return;
        }
        try {
            if (!Arrays.equals(input[1], input[2])) {
                prompts.error(panel, "The new passwords are different.");
                return;
            }
            try {
                auth.changePassword(session, input[0], input[1]);
                prompts.info(panel, "Password", "The admin password was changed.");
            } catch (SecurityException e) {
                if (auth.hasExpired(session)) { // locked after too many wrong passwords, or the session ended
                    prompts.error(panel, e.getMessage() + "\nPlease log in again.");
                    closeWizard();
                } else {                        // a wrong current password: try again (it counts toward the lockout)
                    prompts.error(panel, e.getMessage());
                }
            } catch (IllegalArgumentException e) {
                prompts.error(panel, e.getMessage());
            } catch (RuntimeException e) {
                prompts.error(panel, "The password could not be changed: " + e.getMessage());
            }
        } finally {
            for (char[] a : input) {
                Arrays.fill(a, '\0');
            }
        }
    }

    /** Called every 10 s while the wizard is open: after 5 idle minutes the questions leave the screen. */
    void checkIdle() {
        if (session != null && auth.hasExpired(session)) {
            closeWizard();
            prompts.info(frame.component(), "Session ended",
                    "You were logged out after 5 minutes without activity. Log in again to manage the questions.");
        }
    }

    @Override
    public void logout() {
        closeWizard();
    }

    /** Ends the session and removes the questions (with answers) from the screen. */
    private void closeWizard() {
        idleWatch.stop();
        auth.logout(session);
        session = null;
        changes.clear();
        panel.setUndoRedo(null, null);
        panel.setQuestions(List.of());
        backToStart.run();
    }
}

