package com.eduludo;

import com.eduludo.Model.Question;
import com.eduludo.persistence.DataPaths;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import com.eduludo.View.Prompter;
import org.junit.jupiter.api.Test;

import java.awt.Component;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Start-up: a question bank that was damaged or edited outside the game is detected and can be restored. */
class AppStartupTest {

    /** Answers every confirmation with {@code answer} and records the messages. */
    private static final class Answer implements Prompter {
        final boolean answer;
        final List<String> shown = new ArrayList<>();

        Answer(boolean answer) {
            this.answer = answer;
        }

        @Override public void error(Component p, String m) { shown.add("error: " + m); }
        @Override public void info(Component p, String t, String m) { shown.add("info: " + m); }
        @Override public boolean confirm(Component p, String t, String m) { shown.add("confirm: " + m); return answer; }
        @Override public void rules(Component p) { }
        @Override public boolean login(Component p, boolean c, Function<char[][], String> a) { return false; }
        @Override public Question editQuestion(Component p, Question q) { return null; }
        @Override public char[][] changePassword(Component p) { return null; }
    }

    private static DataPaths tamperedBank() throws Exception {
        DataPaths paths = new DataPaths(Files.createTempDirectory("eduludo-start"));
        AuthService auth = new AuthService(paths.adminCredentials(), Clock.systemUTC(), 1000);
        assertNotNull(App.openQuestionBank(paths, auth, new Answer(false)), "first start creates the bank");
        editOutsideTheGame(paths);
        return paths;
    }

    /** Changes a question's text with plain SQL, as someone with a database tool could. */
    static void editOutsideTheGame(DataPaths paths) throws Exception {
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + paths.database());
             java.sql.Statement st = c.createStatement()) {
            assertEquals(1, st.executeUpdate("UPDATE questions SET text = text || ' (edited)' WHERE id = 1"));
        }
    }

    @Test
    void aTamperedQuestionBankOffersToRestoreTheOriginalQuestions() throws Exception {
        DataPaths paths = tamperedBank();
        Answer yes = new Answer(true);
        QuestionService restored = App.openQuestionBank(paths,
                new AuthService(paths.adminCredentials(), Clock.systemUTC(), 1000), yes);

        assertNotNull(restored, "the game can start");
        assertTrue(yes.shown.get(0).startsWith("confirm: The question bank is damaged"), yes.shown.toString());
        assertEquals(com.eduludo.persistence.QuestionJson.fromJson(
                        com.eduludo.persistence.EncryptedQuestionRepository.readDefaultResource()).size(),
                restored.countByLevel().values().stream().mapToInt(Integer::intValue).sum(), "all built-in questions");
        try (Stream<Path> files = Files.list(paths.base())) {
            assertTrue(files.anyMatch(f -> f.getFileName().toString().startsWith("eduludo.db.damaged-")),
                    "the damaged file is kept as a backup");
        }
    }

    @Test
    void theGameDoesNotStartWhenTheRestoreIsRefused() throws Exception {
        DataPaths paths = tamperedBank();
        Answer no = new Answer(false);
        assertNull(App.openQuestionBank(paths, new AuthService(paths.adminCredentials(), Clock.systemUTC(), 1000), no));
        assertEquals(1, no.shown.size(), "the player was asked");
    }

    /**
     * Iteration 1 defect: when the error dialog itself failed (for example, no display), the crash reporter reported
     * that failure again, forever, and error.log kept growing. Without a display it now writes one entry per error
     * and returns.
     */
    @Test
    void withoutADisplayEachCrashIsLoggedOnceAndNothingLoops() throws Exception {
        assertTrue(java.awt.GraphicsEnvironment.isHeadless(), "the tests run without a display");
        DataPaths paths = new DataPaths(Files.createTempDirectory("eduludo-crash"));
        App.reportCrash(paths, new IllegalStateException("first failure"));
        App.reportCrash(paths, new IllegalStateException("second failure"));
        String log = Files.readString(paths.base().resolve("error.log"), StandardCharsets.UTF_8);
        assertEquals(1, log.split("first failure", -1).length - 1, "logged once");
        assertEquals(1, log.split("second failure", -1).length - 1, "logged once");
    }
}
