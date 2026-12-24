package com.eduludo.persistence;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.security.CryptoBox;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;

/**
 * The question bank in an SQLite database ({@code eduludo.db}, table {@code questions}).
 *
 * <p>Questions are ordinary rows that any SQLite tool can show, but the correct answer is not: column
 * {@code answer_key} holds the answer index encrypted with AES-GCM ({@link CryptoBox}) together with a SHA-256
 * fingerprint of the row. A row whose text or answers were changed outside the game, or whose key was copied from
 * another row, is therefore detected. Table {@code bank_meta} keeps an encrypted seal over the list of question ids
 * (so deleted or added rows are detected too) and the encrypted id of the admin who owns the bank.</p>
 *
 * <p>Every change is one SQL transaction, so a crash leaves either the old or the new bank, never half of it.
 * On the first start the bank is filled from the built-in questions, or taken over from the encrypted
 * {@code questions.dat} file used by Iteration 1 and 2.</p>
 */
public final class SqliteQuestionRepository implements QuestionRepository {

    static final int SCHEMA_VERSION = 1;
    private static final String KEY_VERSION = "v1";

    private final Path file;
    private final CryptoBox crypto;
    private final Supplier<String> defaultJson;
    private final QuestionRepository legacy;

    public SqliteQuestionRepository(Path file, CryptoBox crypto) {
        this(file, crypto, EncryptedQuestionRepository::readDefaultResource, null);
    }

    /**
     * @param legacy the Iteration 2 file store to take the questions and the owner from when the database does not
     *               exist yet (null: start from the built-in questions)
     */
    public SqliteQuestionRepository(Path file, CryptoBox crypto, Supplier<String> defaultJson, QuestionRepository legacy) {
        this.file = file;
        this.crypto = crypto;
        this.defaultJson = defaultJson;
        this.legacy = legacy;
    }

    public Path file() {
        return file;
    }

    // ------------------------------------------------------------------ QuestionRepository

    @Override
    public synchronized List<Question> loadAll() {
        try (Connection c = open()) {
            List<Question> questions = new ArrayList<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, level, topic, text, option_a, option_b, option_c, option_d, "
                         + "answer_key FROM questions ORDER BY id")) {
                while (rs.next()) {
                    questions.add(readRow(rs));
                }
            }
            String seal = meta(c, "seal");
            if (seal == null || !decrypt(seal, "the bank seal").equals(idsFingerprint(questions))) {
                throw new SecurityException("Questions were added to or removed from the database outside the game.");
            }
            return questions;
        } catch (SQLException e) {
            throw new IllegalStateException("The question database could not be read: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void saveAll(List<Question> questions) {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try {
                replaceQuestions(c, questions);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("The question database could not be saved: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized String owner() {
        try (Connection c = open()) {
            String value = meta(c, "owner");
            return value == null ? null : decrypt(value, "the bank owner");
        } catch (SQLException e) {
            throw new IllegalStateException("The question database could not be read: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized void setOwner(String ownerId) {
        try (Connection c = open()) {
            setMeta(c, "owner", ownerId == null ? null : crypto.encrypt(ownerId));
        } catch (SQLException e) {
            throw new IllegalStateException("The question database could not be saved: " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized List<Question> resetToDefaults() {
        try {
            if (Files.exists(file)) {
                String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
                Files.move(file, file.resolveSibling(file.getFileName() + ".before-reset-" + stamp),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not reset the question bank", e);
        }
        try (Connection c = open(false)) {
            createSchema(c);
            c.setAutoCommit(false);
            replaceQuestions(c, QuestionJson.fromJson(defaultJson.get()));
            c.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("The question database could not be created: " + e.getMessage(), e);
        }
        return loadAll();
    }

    // ------------------------------------------------------------------ database

    private Connection open() throws SQLException {
        return open(true);
    }

    /** Opens the database; on the first start creates the tables and fills them (unless {@code fill} is false). */
    private Connection open(boolean fill) throws SQLException {
        boolean isNew = !Files.exists(file);
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create the data folder", e);
        }
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            c.close(); // never leave the connection open on an error
            throw e;
        }
        if (isNew && fill) {
            try {
                createSchema(c);
                firstFill(c);
            } catch (SQLException | RuntimeException e) {
                c.close();
                try {
                    Files.deleteIfExists(file); // no half-created database is left behind
                } catch (IOException ignored) {
                    // the next start tries again
                }
                throw e;
            }
        } else if (!isNew) {
            Integer version;
            try {
                version = schemaVersion(c);
            } catch (SQLException | RuntimeException e) {
                c.close();
                throw e;
            }
            if (version == null) {
                c.close();
                throw new SecurityException("The file is not an EduLudo question database.");
            }
        }
        return c;
    }

    static void createSchema(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS questions ("
                    + "id INTEGER PRIMARY KEY CHECK (id > 0), "
                    + "level TEXT NOT NULL CHECK (level IN ('EASY', 'MEDIUM', 'HARD')), "
                    + "topic TEXT NOT NULL, "
                    + "text TEXT NOT NULL, "
                    + "option_a TEXT NOT NULL, option_b TEXT NOT NULL, option_c TEXT NOT NULL, option_d TEXT NOT NULL, "
                    + "answer_key TEXT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS bank_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
            st.execute("CREATE INDEX IF NOT EXISTS questions_by_level ON questions(level)");
            st.execute("INSERT OR REPLACE INTO bank_meta(key, value) VALUES ('schema_version', '" + SCHEMA_VERSION + "')");
        }
    }

    private void firstFill(Connection c) throws SQLException {
        List<Question> questions;
        String owner = null;
        if (legacy != null) {
            questions = legacy.loadAll(); // a damaged legacy file stops here with its own message
            owner = legacy.owner();
        } else {
            questions = QuestionJson.fromJson(defaultJson.get());
        }
        c.setAutoCommit(false);
        replaceQuestions(c, questions);
        if (owner != null) {
            setMeta(c, "owner", crypto.encrypt(owner));
        }
        c.commit();
        c.setAutoCommit(true);
    }

    private void replaceQuestions(Connection c, List<Question> questions) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("DELETE FROM questions");
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO questions(id, level, topic, text, option_a, "
                + "option_b, option_c, option_d, answer_key) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (Question q : questions) {
                ps.setInt(1, q.id());
                ps.setString(2, q.level().name());
                ps.setString(3, q.topic());
                ps.setString(4, q.text());
                for (int i = 0; i < Question.OPTION_COUNT; i++) {
                    ps.setString(5 + i, q.options().get(i));
                }
                ps.setString(9, crypto.encrypt(KEY_VERSION + "|" + q.correctIndex() + "|" + rowFingerprint(q.id(),
                        q.level().name(), q.topic(), q.text(), q.options())));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        setMeta(c, "seal", crypto.encrypt(idsFingerprint(questions)));
    }

    private Question readRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String level = rs.getString("level");
        String topic = rs.getString("topic");
        String text = rs.getString("text");
        List<String> options = List.of(rs.getString("option_a"), rs.getString("option_b"), rs.getString("option_c"),
                rs.getString("option_d"));
        String[] key = decrypt(rs.getString("answer_key"), "the answer of question " + id).split("\\|", 3);
        if (key.length != 3 || !KEY_VERSION.equals(key[0])
                || !key[2].equals(rowFingerprint(id, level, topic, text, options))) {
            throw new SecurityException("Question " + id + " was changed outside the game.");
        }
        return new Question(id, QuestionLevel.valueOf(level), topic, text, options, Integer.parseInt(key[1]));
    }

    private String decrypt(String value, String what) {
        try {
            return crypto.decrypt(value);
        } catch (RuntimeException e) {
            throw new SecurityException("The question database was changed outside the game (" + what + ").", e);
        }
    }

    private static Integer schemaVersion(Connection c) throws SQLException {
        try {
            String v = meta(c, "schema_version");
            return v == null ? null : Integer.valueOf(v);
        } catch (SQLException | NumberFormatException e) {
            return null; // no bank_meta table: not one of our databases
        }
    }

    private static String meta(Connection c, String key) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT value FROM bank_meta WHERE key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static void setMeta(Connection c, String key, String value) throws SQLException {
        if (value == null) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM bank_meta WHERE key = ?")) {
                ps.setString(1, key);
                ps.executeUpdate();
            }
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO bank_meta(key, value) VALUES (?, ?)")) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ fingerprints

    static String rowFingerprint(int id, String level, String topic, String text, List<String> options) {
        StringBuilder sb = new StringBuilder().append(id).append('\u0000').append(level).append('\u0000')
                .append(topic).append('\u0000').append(text);
        for (String o : options) {
            sb.append('\u0000').append(o);
        }
        return sha256(sb.toString());
    }

    private static String idsFingerprint(List<Question> questions) {
        StringBuilder sb = new StringBuilder();
        questions.stream().mapToInt(Question::id).sorted().forEach(id -> sb.append(id).append(','));
        return sha256(sb.toString());
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
