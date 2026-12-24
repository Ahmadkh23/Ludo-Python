package com.eduludo.persistence;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Question;
import com.eduludo.security.CryptoBox;
import com.eduludo.service.stats.StatisticsService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lecturer's example row is not a played game; damaged rows are counted; the bank file keeps its owner. */
class HistoryAndBankFilesTest {

    private static GameRecord played() {
        return new GameRecord("x", LocalDateTime.of(2026, 12, 1, 18, 30), Difficulty.EASY, 754, List.of(
                new GameRecord.RankedPlayer(1, "Omar", PlayerColor.RED, false),
                new GameRecord.RankedPlayer(2, "Kasem", PlayerColor.GREEN, false)));
    }

    @Test
    void theCourseExampleRowIsNotCountedInTheStatistics() throws Exception {
        Path file = Files.createTempDirectory("eduludo-h").resolve("history.csv");
        CsvHistoryRepository.seedFromCourseTemplate(file);
        CsvHistoryRepository history = new CsvHistoryRepository(file);
        StatisticsService stats = new StatisticsService(history);

        assertEquals(1, history.findAll().size(), "the history screen still shows the lecturer's file as given");
        assertEquals(0, stats.games().size(), "a fresh install has played no games");
        assertEquals("-", stats.overview(stats.games(), null).topPlayer());

        history.save(played());
        assertEquals(1, stats.games().size());
        assertEquals("Omar (1 win)", stats.overview(stats.games(), null).topPlayer());
    }

    @Test
    void damagedRowsAreSkippedAndCounted() throws Exception {
        Path file = Files.createTempDirectory("eduludo-h").resolve("history.csv");
        CsvHistoryRepository history = new CsvHistoryRepository(file);
        history.save(played());
        Files.writeString(file, "this,is,not,a,valid,row\n7,easy,broken-date,A,B,,,00:00:01\n",
                StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
        assertEquals(1, history.findAll().size(), "the good game is still shown");
        assertEquals(2, history.skippedRows());
    }

    @Test
    void theQuestionBankKeepsItsOwnerEncryptedAndCanBeReset() throws Exception {
        Path file = Files.createTempDirectory("eduludo-q").resolve("questions.dat");
        CryptoBox crypto = new CryptoBox("test-secret".toCharArray());
        EncryptedQuestionRepository repo = new EncryptedQuestionRepository(file, crypto);
        List<Question> defaults = repo.loadAll();
        assertNull(repo.owner(), "a new bank has no owner");

        repo.setOwner("admin-1");
        List<Question> fewer = defaults.subList(0, 35);
        repo.saveAll(fewer);
        EncryptedQuestionRepository reopened = new EncryptedQuestionRepository(file, crypto);
        assertEquals("admin-1", reopened.owner(), "the owner is kept when questions are saved");
        assertEquals(fewer, reopened.loadAll());
        assertTrue(!Files.readString(file).contains("admin-1"), "the owner is encrypted with the questions");

        assertEquals(defaults, reopened.resetToDefaults(), "reset brings back the original questions");
        assertNull(reopened.owner(), "and removes the owner");
    }

    @Test
    void aBankInTheOldFormatIsStillRead() throws Exception {
        Path file = Files.createTempDirectory("eduludo-q").resolve("questions.dat");
        CryptoBox crypto = new CryptoBox("test-secret".toCharArray());
        List<Question> defaults = new EncryptedQuestionRepository(file, crypto).loadAll();
        // Iteration 1 files hold a plain JSON array of questions.
        Files.writeString(file, crypto.encrypt(QuestionJson.toJson(defaults)), StandardCharsets.UTF_8);
        EncryptedQuestionRepository repo = new EncryptedQuestionRepository(file, crypto);
        assertEquals(defaults, repo.loadAll());
        assertNull(repo.owner());
    }
}
