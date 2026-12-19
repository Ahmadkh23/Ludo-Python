package com.eduludo.persistence;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.security.CryptoBox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests of the question database (Iteration 3, unit-test class of Kasem Hilf).
 * Test IDs JU-K-01 … JU-K-14 are the ones in the results table of {@code python_tests_3iteration}.
 */
class SqliteQuestionRepositoryTest {

    private static final CryptoBox KEY = new CryptoBox("unit-test-secret".toCharArray());
    private static final List<Question> DEFAULTS = QuestionJson.fromJson(EncryptedQuestionRepository.readDefaultResource());

    private Path db;
    private SqliteQuestionRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        db = Files.createTempDirectory("eduludo-db").resolve("eduludo.db");
        repo = new SqliteQuestionRepository(db, KEY);
    }

    private <T> T sql(SqlWork<T> work) throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement st = c.createStatement()) {
            return work.run(st);
        }
    }

    private interface SqlWork<T> {
        T run(Statement st) throws SQLException;
    }

    private static Question sample(int id) {
        return new Question(id, QuestionLevel.MEDIUM, "Testing", "Question " + id + "?",
                List.of("one", "two", "three", "four"), 2);
    }

    @Test
    @DisplayName("JU-K-01 first start creates the database with all built-in questions")
    void firstStartCreatesTheDatabaseWithAllBuiltInQuestions() {
        assertFalse(Files.exists(db));
        assertEquals(DEFAULTS, repo.loadAll());
        assertTrue(Files.exists(db), "eduludo.db created");
    }

    @Test
    @DisplayName("JU-K-02 every question is a row of the questions table that SQL can read")
    void everyQuestionIsARowThatSqlCanRead() throws Exception {
        repo.loadAll();
        int rows = sql(st -> {
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM questions")) {
                return rs.getInt(1);
            }
        });
        assertEquals(DEFAULTS.size(), rows);
        String text = sql(st -> {
            try (ResultSet rs = st.executeQuery("SELECT text FROM questions WHERE id = " + DEFAULTS.get(0).id())) {
                return rs.getString(1);
            }
        });
        assertEquals(DEFAULTS.get(0).text(), text, "the text is stored as it is");
    }

    @Test
    @DisplayName("JU-K-03 the correct answer is not stored in readable form")
    void theCorrectAnswerIsNotStoredInReadableForm() throws Exception {
        repo.loadAll();
        List<String> keys = sql(st -> {
            List<String> k = new ArrayList<>();
            try (ResultSet rs = st.executeQuery("SELECT answer_key FROM questions")) {
                while (rs.next()) {
                    k.add(rs.getString(1));
                }
            }
            return k;
        });
        assertEquals(DEFAULTS.size(), keys.size());
        assertEquals(keys.size(), keys.stream().distinct().count(), "every key is different (random nonce)");
        for (String k : keys) {
            assertTrue(k.length() > 40, "encrypted, not a digit");
        }
        String columns = sql(st -> {
            StringBuilder names = new StringBuilder();
            try (ResultSet rs = st.executeQuery("PRAGMA table_info(questions)")) {
                while (rs.next()) {
                    names.append(rs.getString("name")).append(' ');
                }
            }
            return names.toString();
        });
        assertFalse(columns.contains("correct"), "no plain correct-answer column: " + columns);
    }

    @Test
    @DisplayName("JU-K-04 saved questions are read back after the database is reopened")
    void savedQuestionsAreReadBackAfterReopening() {
        List<Question> bank = new ArrayList<>(DEFAULTS);
        bank.add(sample(500));
        repo.saveAll(bank);
        assertEquals(bank, new SqliteQuestionRepository(db, KEY).loadAll());
    }

    @Test
    @DisplayName("JU-K-05 a question text edited with SQL is detected")
    void aQuestionTextEditedWithSqlIsDetected() throws Exception {
        repo.loadAll();
        sql(st -> st.executeUpdate("UPDATE questions SET text = 'edited' WHERE id = " + DEFAULTS.get(3).id()));
        SecurityException e = assertThrows(SecurityException.class, () -> repo.loadAll());
        assertTrue(e.getMessage().contains("Question " + DEFAULTS.get(3).id()), e.getMessage());
    }

    @Test
    @DisplayName("JU-K-06 an answer key copied from another row is detected")
    void anAnswerKeyCopiedFromAnotherRowIsDetected() throws Exception {
        repo.loadAll();
        int a = DEFAULTS.get(0).id();
        int b = DEFAULTS.get(1).id();
        sql(st -> st.executeUpdate("UPDATE questions SET answer_key = (SELECT answer_key FROM questions WHERE id = "
                + b + ") WHERE id = " + a));
        assertThrows(SecurityException.class, () -> repo.loadAll());
    }

    @Test
    @DisplayName("JU-K-07 a deleted row is detected")
    void aDeletedRowIsDetected() throws Exception {
        repo.loadAll();
        sql(st -> st.executeUpdate("DELETE FROM questions WHERE id = " + DEFAULTS.get(5).id()));
        SecurityException e = assertThrows(SecurityException.class, () -> repo.loadAll());
        assertTrue(e.getMessage().contains("added to or removed"), e.getMessage());
    }

    @Test
    @DisplayName("JU-K-08 a row copied under a new id is detected")
    void aRowCopiedUnderANewIdIsDetected() throws Exception {
        repo.loadAll();
        sql(st -> st.executeUpdate("INSERT INTO questions SELECT 999, level, topic, text, option_a, option_b, option_c, "
                + "option_d, answer_key FROM questions WHERE id = " + DEFAULTS.get(0).id()));
        assertThrows(SecurityException.class, () -> repo.loadAll());
    }

    @Test
    @DisplayName("JU-K-09 a failed save keeps the old bank (one transaction)")
    void aFailedSaveKeepsTheOldBank() {
        repo.loadAll();
        List<Question> twice = List.of(sample(7), sample(7)); // the same id twice breaks the primary key
        assertThrows(IllegalStateException.class, () -> repo.saveAll(twice));
        assertEquals(DEFAULTS, repo.loadAll(), "nothing of the failed save was kept");
    }

    @Test
    @DisplayName("JU-K-10 the database refuses an unknown level")
    void theDatabaseRefusesAnUnknownLevel() throws Exception {
        repo.loadAll();
        assertThrows(SQLException.class, () -> sql(st -> st.executeUpdate(
                "UPDATE questions SET level = 'EXPERT' WHERE id = " + DEFAULTS.get(0).id())));
    }

    @Test
    @DisplayName("JU-K-11 the admin owner is stored encrypted and can be removed")
    void theOwnerIsStoredEncryptedAndCanBeRemoved() throws Exception {
        assertNull(repo.owner());
        repo.setOwner("admin-42");
        assertEquals("admin-42", new SqliteQuestionRepository(db, KEY).owner());
        String stored = sql(st -> {
            try (ResultSet rs = st.executeQuery("SELECT value FROM bank_meta WHERE key = 'owner'")) {
                return rs.getString(1);
            }
        });
        assertFalse(stored.contains("admin-42"), "not readable in the database");
        repo.setOwner(null);
        assertNull(repo.owner());
    }

    @Test
    @DisplayName("JU-K-12 reset restores the built-in questions, removes the owner and keeps a backup")
    void resetRestoresTheBuiltInQuestionsAndKeepsABackup() throws Exception {
        repo.saveAll(List.of(sample(1)));
        repo.setOwner("admin");
        assertEquals(DEFAULTS, repo.resetToDefaults());
        assertNull(repo.owner());
        try (Stream<Path> files = Files.list(db.getParent())) {
            assertTrue(files.anyMatch(f -> f.getFileName().toString().startsWith("eduludo.db.before-reset-")));
        }
    }

    @Test
    @DisplayName("JU-K-13 the encrypted questions.dat of Iteration 2 is taken over with its owner")
    void theIteration2FileIsTakenOverWithItsOwner() {
        Path dat = db.resolveSibling("questions.dat");
        EncryptedQuestionRepository old = new EncryptedQuestionRepository(dat, KEY);
        List<Question> oldBank = new ArrayList<>(old.loadAll());
        oldBank.add(sample(321));
        old.saveAll(oldBank);
        old.setOwner("admin-from-iteration-2");

        SqliteQuestionRepository taken = new SqliteQuestionRepository(db, KEY,
                EncryptedQuestionRepository::readDefaultResource, old);
        assertEquals(oldBank, taken.loadAll());
        assertEquals("admin-from-iteration-2", taken.owner());
    }

    @Test
    @DisplayName("JU-K-14 a file that is not an EduLudo database is refused")
    void aFileThatIsNotAnEduLudoDatabaseIsRefused() throws Exception {
        Files.writeString(db, "", StandardCharsets.UTF_8); // an empty file is a valid but empty SQLite database
        assertThrows(SecurityException.class, () -> repo.loadAll());
    }
}
