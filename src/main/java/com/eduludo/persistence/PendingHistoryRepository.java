package com.eduludo.persistence;

import com.eduludo.Model.GameRecord;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Decorator around the history file (SRS FR-9.4, FR-9.5): a result that could not be written is kept in
 * {@code history_pending.csv} (same format) and written to {@code history.csv} in order the next time the game
 * starts or another game is written. A pending record whose start time, names and duration are already in the
 * history is dropped instead of written twice. When everything was written the pending file is removed.
 */
public final class PendingHistoryRepository implements HistoryRepository {

    private final HistoryRepository history;
    private final Path pendingFile;
    private final CsvHistoryRepository pending;

    public PendingHistoryRepository(HistoryRepository history, Path pendingFile) {
        this.history = Objects.requireNonNull(history);
        this.pendingFile = pendingFile;
        this.pending = new CsvHistoryRepository(pendingFile);
    }

    /** Writes the waiting results first, then this one. Throws if this record could not be written. */
    @Override
    public synchronized void save(GameRecord record) {
        writePending();
        history.save(record);
    }

    /** Keeps a result that could not be written; it is written later by {@link #writePending()}. */
    @Override
    public synchronized boolean keepForLater(GameRecord record) {
        pending.save(record);
        return true;
    }

    /** Number of results waiting to be written. */
    public synchronized int pendingCount() {
        return Files.exists(pendingFile) ? pending.findAll().size() : 0;
    }

    /**
     * Writes the waiting results to the history, oldest first, and removes the pending file. Results already in
     * the history are skipped (FR-9.5). If writing fails, the results not yet written stay pending.
     *
     * @return how many results were written
     */
    public synchronized int writePending() {
        if (!Files.exists(pendingFile)) {
            return 0;
        }
        List<GameRecord> waiting = new ArrayList<>(pending.findAll());
        waiting.sort(Comparator.comparing(GameRecord::startedAt));
        List<GameRecord> written = new ArrayList<>(history.findAll());
        int count = 0;
        List<GameRecord> left = new ArrayList<>(waiting);
        try {
            for (GameRecord r : waiting) {
                if (written.stream().noneMatch(w -> sameGame(w, r))) {
                    history.save(r);
                    written.add(r);
                    count++;
                }
                left.remove(r);
            }
        } finally {
            rewritePending(left);
        }
        return count;
    }

    /** FR-9.5: the same game is the same start time, the same names in the same places and the same duration. */
    static boolean sameGame(GameRecord a, GameRecord b) {
        return a.startedAt().equals(b.startedAt()) && a.durationSeconds() == b.durationSeconds()
                && a.ranking().stream().map(GameRecord.RankedPlayer::name).toList()
                .equals(b.ranking().stream().map(GameRecord.RankedPlayer::name).toList());
    }

    private void rewritePending(List<GameRecord> left) {
        try {
            Files.deleteIfExists(pendingFile);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not update " + pendingFile.getFileName(), e);
        }
        for (GameRecord r : left) {
            pending.save(r);
        }
    }

    @Override
    public List<GameRecord> findAll() {
        return history.findAll();
    }

    @Override
    public List<GameRecord> findPlayed() {
        return history.findPlayed();
    }

    @Override
    public int skippedRows() {
        return history.skippedRows();
    }
}
