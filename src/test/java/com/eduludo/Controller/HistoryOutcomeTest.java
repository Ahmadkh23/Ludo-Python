package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.PlayerColor;
import com.eduludo.persistence.HistoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS FR-8.3 / FR-9.4: the results screen says what really happened to the result of a finished game. */
class HistoryOutcomeTest {

    private static final GameRecord GAME = new GameRecord("7", LocalDateTime.of(2026, 12, 19, 18, 0), Difficulty.EASY,
            300, List.of(new GameRecord.RankedPlayer(1, "Dana", PlayerColor.RED, false),
            new GameRecord.RankedPlayer(2, "Omar", PlayerColor.BLUE, false)));

    /** A history file that fails the first {@code failures} writes; keepForLater answers {@code keep}. */
    private static final class Flaky implements HistoryRepository {
        int failures;
        Boolean keep;
        final List<GameRecord> saved = new ArrayList<>();
        final List<GameRecord> kept = new ArrayList<>();

        Flaky(int failures, Boolean keep) {
            this.failures = failures;
            this.keep = keep;
        }

        @Override
        public void save(GameRecord record) {
            if (failures-- > 0) {
                throw new IllegalStateException("history.csv is open in another program");
            }
            saved.add(record);
        }

        @Override
        public List<GameRecord> findAll() {
            return saved;
        }

        @Override
        public boolean keepForLater(GameRecord record) {
            if (keep == null) {
                throw new IllegalStateException("disk full");
            }
            if (keep) {
                kept.add(record);
            }
            return keep;
        }
    }

    @Test
    @DisplayName("written at once -> \"Saved to the game history\"")
    void savedAtOnce() {
        Flaky repo = new Flaky(0, true);
        GameController.HistoryOutcome o = GameController.saveToHistory(repo, GAME, m -> false, m -> { });
        assertEquals(GameController.HistoryOutcome.SAVED, o);
        assertEquals("Saved to the game history", o.note);
        assertEquals(List.of(GAME), repo.saved);
    }

    @Test
    @DisplayName("write fails, Retry, then works -> saved once")
    void retryThenSaved() {
        Flaky repo = new Flaky(1, true);
        List<String> asked = new ArrayList<>();
        GameController.HistoryOutcome o = GameController.saveToHistory(repo, GAME, m -> asked.add(m), m -> { });
        assertEquals(GameController.HistoryOutcome.SAVED, o);
        assertEquals(1, asked.size());
        assertEquals(1, repo.saved.size());
    }

    @Test
    @DisplayName("write fails, Keep for later -> \"Not saved yet: kept for later\"")
    void keptForLater() {
        Flaky repo = new Flaky(5, true);
        GameController.HistoryOutcome o = GameController.saveToHistory(repo, GAME, m -> false, m -> { });
        assertEquals(GameController.HistoryOutcome.KEPT_FOR_LATER, o);
        assertTrue(o.note.startsWith("Not saved yet: kept for later"));
        assertEquals(List.of(GAME), repo.kept);
        assertTrue(repo.saved.isEmpty());
    }

    @Test
    @DisplayName("write fails and the result cannot be kept -> \"NOT saved\" and an error is shown")
    void lost() {
        for (Boolean keep : new Boolean[] {false, null}) {
            Flaky repo = new Flaky(5, keep);
            List<String> errors = new ArrayList<>();
            GameController.HistoryOutcome o = GameController.saveToHistory(repo, GAME, m -> false, errors::add);
            assertEquals(GameController.HistoryOutcome.LOST, o);
            assertEquals("NOT saved to the game history", o.note);
            assertEquals(1, errors.size(), "the player is told: " + errors);
        }
    }
}
