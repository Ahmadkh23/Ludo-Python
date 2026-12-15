package com.eduludo.persistence;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS FR-9.4 and FR-9.5: results that could not be written are kept and written later, never twice. */
class PendingHistoryRepositoryTest {

    private static GameRecord game(int hour, String winner) {
        return new GameRecord("x", LocalDateTime.of(2026, 12, 14, hour, 0), Difficulty.EASY, 600, List.of(
                new GameRecord.RankedPlayer(1, winner, null, false), new GameRecord.RankedPlayer(2, "Bob", null, false)));
    }

    /** A history that fails while {@code broken} is true, like a file locked by another program. */
    private static final class FlakyHistory implements HistoryRepository {
        final List<GameRecord> rows = new ArrayList<>();
        boolean broken;

        @Override
        public void save(GameRecord record) {
            if (broken) {
                throw new IllegalStateException("history.csv is open in another program");
            }
            rows.add(record);
        }

        @Override
        public List<GameRecord> findAll() {
            return new ArrayList<>(rows);
        }
    }

    @Test
    @DisplayName("FR-9.4 a result kept for later is written, oldest first, at the next write; the file is removed")
    void keptResultsAreWrittenLaterInOrder() throws Exception {
        Path dir = Files.createTempDirectory("pending");
        FlakyHistory history = new FlakyHistory();
        PendingHistoryRepository repo = new PendingHistoryRepository(history, dir.resolve("history_pending.csv"));
        history.broken = true;
        assertThrows(IllegalStateException.class, () -> repo.save(game(11, "Ann")));
        assertTrue(repo.keepForLater(game(11, "Ann")));
        assertTrue(repo.keepForLater(game(10, "Cy")));
        assertEquals(2, repo.pendingCount());

        history.broken = false;
        repo.save(game(12, "Dee"));
        assertEquals(List.of("Cy", "Ann", "Dee"), history.rows.stream().map(GameRecord::winnerName).toList(),
                "pending results first, oldest first, then the new game");
        assertFalse(Files.exists(dir.resolve("history_pending.csv")), "nothing left pending");
    }

    @Test
    @DisplayName("FR-9.5 a pending result already in the history is not written again")
    void aPendingResultAlreadyInTheHistoryIsDropped() throws Exception {
        FlakyHistory history = new FlakyHistory();
        PendingHistoryRepository repo = new PendingHistoryRepository(history,
                Files.createTempDirectory("pending").resolve("history_pending.csv"));
        history.rows.add(game(9, "Ann"));
        repo.keepForLater(game(9, "Ann"));
        assertEquals(0, repo.writePending(), "the same start time, names and duration: dropped");
        assertEquals(1, history.rows.size());
        assertEquals(0, repo.pendingCount());
    }

    @Test
    @DisplayName("FR-9.4 if writing still fails, the results stay pending")
    void resultsStayPendingWhileTheHistoryCannotBeWritten() throws Exception {
        FlakyHistory history = new FlakyHistory();
        PendingHistoryRepository repo = new PendingHistoryRepository(history,
                Files.createTempDirectory("pending").resolve("history_pending.csv"));
        repo.keepForLater(game(9, "Ann"));
        history.broken = true;
        assertThrows(IllegalStateException.class, repo::writePending);
        assertEquals(1, repo.pendingCount(), "still waiting");
        history.broken = false;
        assertEquals(1, repo.writePending());
    }

    @Test
    @DisplayName("NFR-06 a write that is cut off leaves history.csv with every earlier record and its header")
    void anInterruptedWriteLeavesTheOldFileWhole() throws Exception {
        Path dir = Files.createTempDirectory("nfr06");
        Path file = dir.resolve("history.csv");
        CsvHistoryRepository csv = new CsvHistoryRepository(file);
        csv.save(game(8, "Zoe"));
        csv.save(game(9, "Ann"));
        byte[] before = Files.readAllBytes(file);
        // Fault injection: the temporary file cannot replace history.csv (a folder of that name is in the way),
        // which is where a forced close would stop the write.
        Files.createDirectories(dir.resolve("history.csv.tmp"));
        Files.writeString(dir.resolve("history.csv.tmp").resolve("x"), "block");
        assertThrows(RuntimeException.class, () -> csv.save(game(10, "Cy")));
        assertEquals(new String(before, java.nio.charset.StandardCharsets.UTF_8),
                Files.readString(file), "history.csv unchanged");
        assertEquals(2, csv.findAll().size(), "both earlier records are still readable");
        assertTrue(Files.readAllLines(file).get(0).startsWith("gameID,"), "header kept");
    }

    @Test
    @DisplayName("FR-9.4 with the real history file: the pending result gets the next game ID")
    void withTheRealHistoryFile() throws Exception {
        Path dir = Files.createTempDirectory("pending");
        CsvHistoryRepository csv = new CsvHistoryRepository(dir.resolve("history.csv"));
        PendingHistoryRepository repo = new PendingHistoryRepository(csv, dir.resolve("history_pending.csv"));
        csv.save(game(8, "Zoe"));
        repo.keepForLater(game(9, "Ann"));
        assertEquals(1, repo.writePending());
        assertEquals(List.of("2", "1"), csv.findAll().stream().map(GameRecord::id).toList(), "IDs 1 and 2");
        assertFalse(PendingHistoryRepository.sameGame(game(9, "Ann"), game(9, "Cy")), "other names: another game");
    }
}
