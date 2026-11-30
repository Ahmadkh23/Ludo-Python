package com.eduludo.persistence;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameSnapshot;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.QuestionLevel;
import com.eduludo.Model.SquareType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Iteration 2, F1: the caretaker of the Memento pattern keeps the saved game in a JSON file. */
class JsonSavedGameRepositoryTest {

    @TempDir
    Path dir;

    private static GameSnapshot sample() {
        return new GameSnapshot(GameSnapshot.CURRENT_VERSION, Difficulty.MEDIUM, 1_700_000_000_000L, 754, 1, 2, true,
                false, true,
                List.of(new GameSnapshot.PlayerState("Alice", PlayerColor.RED, false, false, List.of(-1, 0, 12, 115)),
                        new GameSnapshot.PlayerState("Bob \"the bot\"", PlayerColor.GREEN, true, true,
                                List.of(3, -1, -1, 40))),
                List.of(),
                List.of(new GameSnapshot.SpecialSquare(0, 3, SquareType.SAFE, null),
                        new GameSnapshot.SpecialSquare(0, 5, SquareType.QUESTION, QuestionLevel.HARD),
                        new GameSnapshot.SpecialSquare(2, 0, SquareType.SURPRISE, null)));
    }

    @Test
    void aSavedGameIsReadBackUnchanged() {
        SavedGameRepository repo = new JsonSavedGameRepository(dir.resolve("saved-game.json"));
        assertFalse(repo.exists(), "nothing saved yet");
        assertTrue(repo.load().isEmpty(), "load without a file");
        repo.save(sample());
        assertTrue(repo.exists(), "file written");
        assertEquals(sample(), repo.load().orElseThrow(), "every field survives the round trip");
        assertFalse(Files.exists(dir.resolve("saved-game.json.tmp")), "no temporary file left behind");
    }

    @Test
    void savingAgainReplacesTheOldGameAndDeleteForgetsIt() {
        SavedGameRepository repo = new JsonSavedGameRepository(dir.resolve("saved-game.json"));
        repo.save(sample());
        GameSnapshot other = new GameSnapshot(1, Difficulty.EASY, 5, 1, 0, 0, false, false, false,
                sample().players(), List.of(), List.of());
        repo.save(other);
        assertEquals(other, repo.load().orElseThrow(), "the newest save wins");
        repo.delete();
        assertFalse(repo.exists(), "deleted");
        repo.delete(); // deleting twice is harmless
    }

    @Test
    void aDamagedFileIsReportedClearly() throws IOException {
        Path file = dir.resolve("saved-game.json");
        SavedGameRepository repo = new JsonSavedGameRepository(file);
        for (String damaged : List.of("{not json", "[]", "{\"version\":1}",
                "{\"version\":1,\"difficulty\":\"IMPOSSIBLE\"}")) {
            Files.writeString(file, damaged);
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, repo::load, damaged);
            assertTrue(e.getMessage().startsWith("The saved game file is damaged"), e.getMessage());
        }
    }

    @Test
    void theFileIsPlainReadableJson() throws IOException {
        Path file = dir.resolve("sub").resolve("saved-game.json");
        new JsonSavedGameRepository(file).save(sample());
        String text = Files.readString(file);
        assertTrue(text.contains("\"difficulty\""), text);
        assertTrue(text.contains("\"MEDIUM\""), text);
        assertTrue(text.contains("Bob \\\"the bot\\\""), "quotes in names are escaped");
    }
}
