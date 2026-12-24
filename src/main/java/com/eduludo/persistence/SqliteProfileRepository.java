package com.eduludo.persistence;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Profile;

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
 * Player profiles in the SQLite file {@code profiles.db} (SRS FR-12.1). Table {@code profiles}: the name is the
 * primary key and is compared ignoring case ({@code COLLATE NOCASE}); the colour has a CHECK constraint.
 * Every change is one SQL statement (INSERT, UPDATE or DELETE). The game history is never touched.
 */
public final class SqliteProfileRepository implements ProfileRepository {

    private final Path file;

    public SqliteProfileRepository(Path file) {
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
            StringBuilder colours = new StringBuilder();
            for (PlayerColor pc : PlayerColor.values()) {
                colours.append(colours.length() == 0 ? "" : ", ").append('\'').append(pc.name()).append('\'');
            }
            st.execute("CREATE TABLE IF NOT EXISTS profiles ("
                    + "name TEXT PRIMARY KEY COLLATE NOCASE CHECK (length(name) BETWEEN 1 AND 20), "
                    + "colour TEXT NOT NULL CHECK (colour IN (" + colours + ")))");
        } catch (SQLException | RuntimeException e) {
            c.close();
            throw e;
        }
        return c;
    }

    @Override
    public List<Profile> loadAll() {
        try (Connection c = open();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT name, colour FROM profiles ORDER BY name COLLATE NOCASE")) {
            List<Profile> out = new ArrayList<>();
            while (rs.next()) {
                try {
                    out.add(new Profile(rs.getString(1), PlayerColor.valueOf(rs.getString(2))));
                } catch (IllegalArgumentException e) {
                    // a row changed by hand to something invalid is skipped
                }
            }
            return out;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read the profiles: " + e.getMessage(), e);
        }
    }

    @Override
    public void add(Profile profile) {
        try (Connection c = open();
             PreparedStatement ps = c.prepareStatement("INSERT INTO profiles(name, colour) VALUES (?, ?)")) {
            ps.setString(1, profile.name());
            ps.setString(2, profile.colour().name());
            ps.executeUpdate();
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                throw new IllegalArgumentException("A profile named " + profile.name() + " already exists.", e);
            }
            throw new IllegalStateException("Could not save the profile: " + e.getMessage(), e);
        }
    }

    @Override
    public void changeColour(String name, PlayerColor colour) {
        update("UPDATE profiles SET colour = ? WHERE name = ?", colour.name(), name);
    }

    @Override
    public void delete(String name) {
        update("DELETE FROM profiles WHERE name = ?", null, name);
    }

    private void update(String sql, String colour, String name) {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            if (colour != null) {
                ps.setString(i++, colour);
            }
            ps.setString(i, name.strip());
            if (ps.executeUpdate() == 0) {
                throw new IllegalArgumentException("No profile named " + name);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not change the profile: " + e.getMessage(), e);
        }
    }
}
