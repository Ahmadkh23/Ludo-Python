package com.eduludo.persistence;

import java.nio.file.Path;

/**
 * Where the game keeps its files: {@code <user home>/.eduludo/} by default. The user's home folder is always
 * writable, even when the game is installed in "Program Files". Override with {@code -Deduludo.data=<folder>}.
 */
public final class DataPaths {

    private final Path base;

    public DataPaths(Path base) {
        this.base = base;
    }

    public static DataPaths defaults() {
        String override = System.getProperty("eduludo.data");
        if (override != null && !override.isBlank()) {
            return new DataPaths(Path.of(override));
        }
        return new DataPaths(Path.of(System.getProperty("user.home"), ".eduludo"));
    }

    public Path base() {
        return base;
    }

    /** The SQLite database with the question bank. */
    public Path database() {
        return base.resolve("eduludo.db");
    }

    /**
     * The SQLite database with the player profiles (SRS FR-12.1). It is a separate file, so restoring a damaged
     * question bank never removes the profiles.
     */
    public Path profiles() {
        return base.resolve("profiles.db");
    }

    /** The SQLite database with the answers people gave, for the learning report. */
    public Path learning() {
        return base.resolve("learning.db");
    }

    /** The encrypted question file of Iteration 1 and 2; taken over into the database on the first start. */
    public Path questions() {
        return base.resolve("questions.dat");
    }

    public Path history() {
        return base.resolve("history.csv");
    }

    /** The saved games, one file per game (SRS FR-11.3). */
    public Path saves() {
        return base.resolve("saves");
    }

    /** Results waiting to be written to the history (SRS FR-9.4). */
    public Path pendingHistory() {
        return base.resolve("history_pending.csv");
    }

    public Path adminCredentials() {
        return base.resolve("admin.properties");
    }

    /** The interrupted game the player chose to save, if any. */
    public Path savedGame() {
        return base.resolve("saved-game.json");
    }
}

