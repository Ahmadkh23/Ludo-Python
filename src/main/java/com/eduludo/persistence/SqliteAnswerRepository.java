package com.eduludo.persistence;

import com.eduludo.Model.AnswerRecord;
import com.eduludo.Model.QuestionLevel;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * The answers for the learning report in the SQLite file {@code learning.db}. It is a file of its own: the course
 * fixed the columns of {@code history.csv}, and a problem here can never touch the question bank.
 */
public final class SqliteAnswerRepository implements AnswerRepository {

    private final Path file;

    public SqliteAnswerRepository(Path file) {
        this.file = file;
    }

    private Connection open() throws SQLException {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create the data folder", e);
        }
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS answers ("
                    + "id INTEGER PRIMARY KEY, player TEXT NOT NULL, topic TEXT NOT NULL, "
                    + "level TEXT NOT NULL CHECK (level IN ('EASY', 'MEDIUM', 'HARD')), "
                    + "correct INTEGER NOT NULL CHECK (correct IN (0, 1)), answered_at INTEGER NOT NULL)");
        } catch (SQLException | RuntimeException e) {
            c.close();
            throw e;
        }
        return c;
    }

    @Override
    public void add(AnswerRecord a) {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO answers(player, topic, level, correct, answered_at) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, a.player());
            ps.setString(2, a.topic());
            ps.setString(3, a.level().name());
            ps.setInt(4, a.correct() ? 1 : 0);
            ps.setLong(5, a.answeredAtMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not save the answer: " + e.getMessage(), e);
        }
    }

    @Override
    public List<AnswerRecord> loadAll() {
        if (!Files.exists(file)) {
            return List.of();
        }
        try (Connection c = open(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT player, topic, level, correct, answered_at FROM answers ORDER BY id")) {
            List<AnswerRecord> out = new ArrayList<>();
            while (rs.next()) {
                out.add(new AnswerRecord(rs.getString(1), rs.getString(2), QuestionLevel.valueOf(rs.getString(3)),
                        rs.getInt(4) == 1, rs.getLong(5)));
            }
            return out;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read the answers: " + e.getMessage(), e);
        }
    }
}
