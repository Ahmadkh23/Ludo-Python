package com.eduludo.persistence;

import com.eduludo.Model.GameRecord;

import java.util.List;

/**
 * DAO / Repository pattern: storage of finished games.
 * <p>
 * The course will publish a fixed schema for the history. When it arrives, write a new class that
 * implements this interface with that exact schema and change one line in {@code App}. No other code changes.
 */
public interface HistoryRepository {

    void save(GameRecord record);

    /** All games, newest first. */
    List<GameRecord> findAll();

    /**
     * The games that were really played, newest first: without example rows that came with the file (the course
     * template has one). Used for the statistics.
     */
    default List<GameRecord> findPlayed() {
        return findAll();
    }

    /**
     * Keeps a result that could not be saved, to be written later (SRS FR-9.4).
     *
     * @return false if this repository cannot keep results for later
     */
    default boolean keepForLater(GameRecord record) {
        return false;
    }

    /** How many damaged rows the last {@link #findAll()} skipped (0 if none). */
    default int skippedRows() {
        return 0;
    }
}

