package com.eduludo.service.command;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.security.AdminSession;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Iteration 2, F4: undo and redo in the question manager with the Command pattern. */
class QuestionCommandTest {

    @TempDir
    Path dir;

    private final List<Question> stored = new ArrayList<>();
    private QuestionService bank;
    private AdminSession session;
    private Supplier<AdminSession> login;
    private final CommandHistory history = new CommandHistory();

    @BeforeEach
    void setUp() {
        int id = 1;
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < 11; i++) {
                stored.add(q(id++, level, "Question " + id));
            }
        }
        QuestionRepository repo = new QuestionRepository() {
            public List<Question> loadAll() { return new ArrayList<>(stored); }
            public void saveAll(List<Question> questions) {
                stored.clear();
                stored.addAll(questions);
            }
        };
        AuthService auth = new AuthService(dir.resolve("admin.properties"), Clock.systemUTC(), 1000);
        auth.createAdmin("secret123".toCharArray());
        session = auth.login("secret123".toCharArray());
        login = () -> session;
        bank = new QuestionService(repo, auth, new Random(1));
    }

    private static Question q(int id, QuestionLevel level, String text) {
        return new Question(id, level, "Topic", text, List.of("a", "b", "c", "d"), 0);
    }

    private List<Integer> ids() {
        return bank.listAll(session).stream().map(Question::id).toList();
    }

    @Test
    void addCanBeUndoneAndRedoneWithTheSameNumber() {
        AddQuestionCommand add = new AddQuestionCommand(bank, login, q(0, QuestionLevel.HARD, "New one"));
        assertEquals("add question", add.description(), "before it ran");
        history.execute(add);
        int id = add.stored().id();
        assertEquals(34, id, "next free number");
        assertTrue(ids().contains(id), "added");
        assertEquals("add question #34", history.undoDescription(), "Undo button text");

        history.undo();
        assertFalse(ids().contains(id), "undo removed it");
        assertEquals("add question #34", history.redoDescription(), "Redo button text");

        history.redo();
        assertEquals("New one", bank.find(session, id).text(), "redo put back the same question, same number");
        assertTrue(history.canUndo() && !history.canRedo(), "stacks after redo");
    }

    @Test
    void editCanBeUndone() {
        Question before = bank.find(session, 5);
        Question after = q(5, QuestionLevel.MEDIUM, "Better wording");
        history.execute(new EditQuestionCommand(bank, login, before, after));
        assertEquals("Better wording", bank.find(session, 5).text(), "edited");
        history.undo();
        assertEquals(before, bank.find(session, 5), "old version back");
        history.redo();
        assertEquals(after, bank.find(session, 5), "edit again");
        assertThrows(IllegalArgumentException.class,
                () -> new EditQuestionCommand(bank, login, before, q(6, QuestionLevel.EASY, "x")), "number must stay");
    }

    @Test
    void deleteCanBeUndoneAndTheQuestionKeepsItsNumber() {
        Question victim = bank.find(session, 12);
        history.execute(new DeleteQuestionCommand(bank, login, victim));
        assertFalse(ids().contains(12), "deleted");
        history.undo();
        assertEquals(victim, bank.find(session, 12), "restored with the same number and answers");
        assertEquals(ids().stream().sorted().toList(), ids(), "the list stays in number order");
    }

    @Test
    void aNewChangeClearsTheRedoStack() {
        history.execute(new DeleteQuestionCommand(bank, login, bank.find(session, 1)));
        history.undo();
        assertTrue(history.canRedo(), "redo available");
        history.execute(new DeleteQuestionCommand(bank, login, bank.find(session, 2)));
        assertFalse(history.canRedo(), "the old redo no longer applies");
        assertNull(history.redoDescription(), "no redo text");
    }

    @Test
    void aRefusedChangeIsNotRecordedAndAFailedUndoKeepsTheStacks() {
        // The bank keeps at least 30 questions: deleting one of each level (33 -> 30) works, a 4th is refused.
        for (int id : new int[] {1, 12, 23}) {
            history.execute(new DeleteQuestionCommand(bank, login, bank.find(session, id)));
        }
        Question fourth = bank.find(session, 2);
        assertThrows(IllegalStateException.class,
                () -> history.execute(new DeleteQuestionCommand(bank, login, fourth)), "bank rule still applies");
        assertEquals("delete question #23", history.undoDescription(), "the refused delete was not recorded");

        // Someone re-created #23 meanwhile: undoing the delete must fail without losing the history.
        bank.restore(session, q(23, QuestionLevel.HARD, "again"));
        assertThrows(IllegalStateException.class, history::undo, "cannot restore over an existing question");
        assertEquals("delete question #23", history.undoDescription(), "still on the undo stack");
        assertFalse(history.canRedo(), "nothing moved to redo");
    }

    @Test
    void commandsUseTheCurrentSessionSoALoggedOutAdminCannotUndo() {
        history.execute(new AddQuestionCommand(bank, login, q(0, QuestionLevel.EASY, "x")));
        session = null;
        assertThrows(SecurityException.class, history::undo, "the receiver still checks the login");
        assertTrue(history.canUndo(), "kept for when the admin is back");
    }

    @Test
    void theHistoryHasALimitAndCanBeCleared() {
        for (int i = 0; i < CommandHistory.LIMIT + 5; i++) {
            history.execute(new EditQuestionCommand(bank, login, bank.find(session, 7), q(7, QuestionLevel.EASY, "v" + i)));
        }
        int undone = 0;
        while (history.canUndo()) {
            history.undo();
            undone++;
        }
        assertEquals(CommandHistory.LIMIT, undone, "only the last " + CommandHistory.LIMIT + " changes are kept");
        history.clear();
        assertFalse(history.canUndo() || history.canRedo(), "cleared at logout");
        assertThrows(IllegalStateException.class, history::undo, "nothing to undo");
        assertThrows(IllegalStateException.class, history::redo, "nothing to redo");
    }
}
