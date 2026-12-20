package com.eduludo.Controller;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.View.AdminPanel;
import com.eduludo.View.MainFrame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.eduludo.Controller.Fakes.onEdt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The question manager controller, the client of the Command pattern: login, add / edit / delete through commands,
 * undo and redo, logout, an expired session, password change, and a deleted password file.
 */
class AdminControllerTest {

    private static final char[] PASSWORD = "ludo2026".toCharArray();

    /** A clock the test can move forward. */
    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-06T10:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final TestClock clock = new TestClock();
    private final Fakes.Window window = new Fakes.Window();
    private final Fakes.Prompts prompts = new Fakes.Prompts();
    private final Fakes.Questions bank = new Fakes.Questions();
    private Path credentials;
    private AuthService auth;
    private QuestionService questions;
    private AdminController admin;
    private int backToStart;

    @BeforeEach
    void setUp() throws Exception {
        credentials = Files.createTempDirectory("eduludo-admin").resolve("admin.properties");
        auth = new AuthService(credentials, clock, 1000);
        questions = new QuestionService(bank, auth, new Random(1));
        auth.bindTo(questions);
        onEdt(() -> admin = new AdminController(auth, questions, new AdminPanel(), window, () -> backToStart++,
                prompts));
        prompts.login = (create, attempt) -> attempt.apply(create
                ? new char[][] {PASSWORD.clone(), PASSWORD.clone()} : new char[][] {PASSWORD.clone()}) == null;
    }

    /** The number of questions shipped with the game. */
    private static final int BUILT_IN = Fakes.defaultQuestions().size();

    private int total() {
        return questions.countByLevel().values().stream().mapToInt(Integer::intValue).sum();
    }

    private Question question(int id) {
        return bank.stored.stream().filter(q -> q.id() == id).findFirst().orElseThrow();
    }

    @Test
    void theFirstVisitCreatesThePasswordAndOpensTheManager() {
        onEdt(admin::open);
        assertEquals("login: create", prompts.shown.get(0));
        assertTrue(auth.isConfigured(), "password created");
        assertNotNull(bank.owner, "the question bank now belongs to this admin");
        assertEquals(MainFrame.ADMIN, window.shown);
    }

    @Test
    void aWrongPasswordKeepsTheManagerClosed() {
        auth.createAdmin(PASSWORD);
        String[] reason = new String[1];
        prompts.login = (create, attempt) -> {
            reason[0] = attempt.apply(new char[][] {"wrong123".toCharArray()});
            return false; // the player gives up
        };
        onEdt(admin::open);
        assertTrue(reason[0].startsWith("Wrong password"), reason[0]);
        assertNull(window.shown, "manager not opened");
    }

    @Test
    void deleteUndoRedoAndLogoutGoThroughTheCommandHistory() {
        onEdt(admin::open);
        Question q12 = question(12);
        prompts.confirmAnswers.add(true);
        onEdt(() -> admin.delete(q12));
        assertEquals(BUILT_IN - 1, total(), "deleted");

        onEdt(admin::undo);
        assertEquals(BUILT_IN, total(), "undo puts it back");
        assertEquals(q12, question(12), "with its own number and text");

        onEdt(admin::redo);
        assertEquals(BUILT_IN - 1, total(), "redo deletes it again");

        onEdt(admin::logout);
        assertEquals(1, backToStart, "back to the main menu");
        onEdt(admin::undo);
        assertEquals(BUILT_IN - 1, total(), "the history is cleared at logout");
        assertTrue(prompts.shown.stream().noneMatch(s -> s.startsWith("error")), prompts.shown.toString());
    }

    @Test
    void deletingNeedsAConfirmation() {
        onEdt(admin::open);
        prompts.confirmAnswers.add(false);
        onEdt(() -> admin.delete(question(3)));
        assertEquals(BUILT_IN, total());
    }

    @Test
    void addingAndEditingUseTheEditorAndCanBeUndone() {
        onEdt(admin::open);
        prompts.editorAnswers.add(new Question(0, QuestionLevel.HARD, "Scrum", "Who owns the backlog?",
                List.of("PO", "SM", "Team", "Customer"), 0));
        onEdt(admin::add);
        assertEquals(BUILT_IN + 1, total(), "added");

        Question old = question(5);
        Question changed = new Question(5, old.level(), old.topic(), "Changed text?", old.options(), old.correctIndex());
        prompts.editorAnswers.add(changed);
        onEdt(() -> admin.edit(old));
        assertEquals("Changed text?", question(5).text());

        onEdt(admin::undo);
        assertEquals(old.text(), question(5).text(), "edit undone");
        onEdt(admin::undo);
        assertEquals(BUILT_IN, total(), "add undone");
    }

    @Test
    void afterFiveIdleMinutesTheWizardClosesWithoutAClick() {
        onEdt(admin::open);
        assertEquals(MainFrame.ADMIN, window.shown);
        clock.now = clock.now.plus(java.time.Duration.ofMinutes(4));
        onEdt(admin::checkIdle);
        assertEquals(0, backToStart, "4 idle minutes: still open");
        clock.now = clock.now.plus(java.time.Duration.ofMinutes(1));
        onEdt(admin::checkIdle);
        assertEquals(1, backToStart, "FR-10.3: 5 idle minutes end the session and leave the wizard");
        assertTrue(prompts.shown.stream().anyMatch(s -> s.contains("5 minutes without activity")), prompts.shown.toString());
    }

    @Test
    void aNewQuestionNeedsATopic() {
        onEdt(admin::open);
        prompts.editorAnswers.add(new Question(0, QuestionLevel.EASY, " ", "Which test sees the code?",
                List.of("White box", "Black box", "Smoke", "Usability"), 0));
        onEdt(admin::add);
        assertEquals(BUILT_IN, total(), "FR-10.4: nothing is saved without a topic");
        assertTrue(prompts.shown.stream().anyMatch(s -> s.contains("Topic must not be empty")), prompts.shown.toString());
    }

    @Test
    void aCancelledEditorChangesNothing() {
        onEdt(admin::open);
        onEdt(admin::add); // the editor returns null: cancelled
        assertEquals(BUILT_IN, total());
    }

    @Test
    void aRefusedChangeShowsTheReason() {
        // Keep exactly the minimum of 30 questions: deleting one more must be refused.
        List<Question> thirty = new java.util.ArrayList<>();
        for (QuestionLevel level : QuestionLevel.values()) {
            bank.stored.stream().filter(q -> q.level() == level).limit(10).forEach(thirty::add);
        }
        bank.stored = thirty;
        questions = new QuestionService(bank, auth, new Random(1));
        auth.bindTo(questions);
        onEdt(() -> admin = new AdminController(auth, questions, new AdminPanel(), window, () -> backToStart++,
                prompts));
        onEdt(admin::open);
        Map<QuestionLevel, Integer> before = questions.countByLevel();
        prompts.confirmAnswers.add(true);
        onEdt(() -> admin.delete(bank.stored.get(0)));
        assertTrue(prompts.last().startsWith("error: "), prompts.shown.toString());
        assertEquals(before, questions.countByLevel(), "nothing deleted");
    }

    @Test
    void anExpiredSessionSendsTheAdminBackToTheMenu() {
        onEdt(admin::open);
        clock.now = clock.now.plus(AuthService.SESSION_TTL).plus(Duration.ofMinutes(1));
        prompts.confirmAnswers.add(true);
        onEdt(() -> admin.delete(question(7)));
        assertTrue(prompts.shown.stream().anyMatch(s -> s.contains("Please log in again")), prompts.shown.toString());
        assertEquals(1, backToStart);
        assertEquals(BUILT_IN, total(), "nothing changed without a valid session");
    }

    @Test
    void thePasswordCanBeChanged() {
        onEdt(admin::open);
        prompts.passwordAnswers.add(new char[][] {PASSWORD.clone(), "newpass99".toCharArray(), "other999".toCharArray()});
        onEdt(admin::changePassword);
        assertEquals("error: The new passwords are different.", prompts.last());

        prompts.passwordAnswers.add(new char[][] {PASSWORD.clone(), "newpass99".toCharArray(), "newpass99".toCharArray()});
        onEdt(admin::changePassword);
        assertEquals("info: The admin password was changed.", prompts.last());
        assertTrue(auth.isValid(auth.login("newpass99".toCharArray())), "the new password works");
    }

    @Test
    void wrongCurrentPasswordsKeepTheManagerOpenUntilTheLockout() {
        onEdt(admin::open);
        for (int i = 1; i < AuthService.MAX_ATTEMPTS; i++) {
            prompts.passwordAnswers.add(new char[][] {"wrong9999".toCharArray(), "newpass99".toCharArray(),
                    "newpass99".toCharArray()});
            onEdt(admin::changePassword);
            assertTrue(prompts.last().contains((AuthService.MAX_ATTEMPTS - i) + " attempts left"), prompts.last());
            assertEquals(0, backToStart, "a wrong current password does not close the question manager");
        }
        prompts.passwordAnswers.add(new char[][] {"wrong9999".toCharArray(), "newpass99".toCharArray(),
                "newpass99".toCharArray()});
        onEdt(admin::changePassword);
        assertTrue(prompts.last().contains("locked") && prompts.last().contains("Please log in again"), prompts.last());
        assertEquals(1, backToStart, "the 5th wrong password ends the session");
        assertThrows(SecurityException.class, () -> auth.login(PASSWORD.clone()), "login is locked");
    }

    @Test
    void aDeletedPasswordFileDoesNotGiveAccessToTheChangedQuestions() throws Exception {
        onEdt(admin::open);
        prompts.editorAnswers.add(new Question(0, QuestionLevel.EASY, "Agile", "Secret question?",
                List.of("a", "b", "c", "d"), 1));
        onEdt(admin::add);
        onEdt(admin::logout);
        String firstOwner = bank.owner;
        Files.delete(credentials); // someone at the computer deletes the password file

        assertTrue(auth.isPasswordFileMissing());
        assertThrows(SecurityException.class, () -> auth.createAdmin("hacker123".toCharArray()),
                "a new password cannot simply be created");

        prompts.confirmAnswers.add(false);
        onEdt(admin::open);
        assertTrue(prompts.last().startsWith("confirm: The admin password file was deleted"), prompts.last());
        assertEquals(BUILT_IN + 1, total(), "nothing changed when the reset is refused");
        assertFalse(auth.isConfigured());

        prompts.confirmAnswers.add(true);
        onEdt(admin::open);
        assertEquals(BUILT_IN, total(), "only the original questions are available to the new admin");
        assertTrue(bank.stored.stream().noneMatch(q -> q.text().equals("Secret question?")));
        assertTrue(auth.isConfigured(), "new password set");
        assertNotEquals(firstOwner, bank.owner, "the bank belongs to the new admin");
        assertThrows(SecurityException.class, questions::resetForNewAdmin, "no reset while a password exists");
    }
}
