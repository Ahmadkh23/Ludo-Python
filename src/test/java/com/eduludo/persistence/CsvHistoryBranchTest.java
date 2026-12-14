package com.eduludo.persistence;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import com.eduludo.Model.GameRecord.RankedPlayer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * White-box tests of the history CSV: each decision in the reader and the writer (quoted fields, damaged rows,
 * invalid rankings and names) is taken both ways.
 */
class CsvHistoryBranchTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 10, 0);

    private static GameRecord record(long seconds, RankedPlayer... players) {
        return new GameRecord("x", START, Difficulty.EASY, seconds, List.of(players));
    }

    private static RankedPlayer p(int place, String name) {
        return new RankedPlayer(place, name, null, false);
    }

    private static Path fileWith(String... rows) throws Exception {
        Path file = Files.createTempDirectory("eduludo-csv").resolve("history.csv");
        StringBuilder text = new StringBuilder(CsvHistoryRepository.HEADER).append('\n');
        for (String row : rows) {
            text.append(row).append('\n');
        }
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    @Test
    void quotedFieldsKeepCommasAndDoubledQuotes() {
        assertEquals(List.of("a", "b,c", "d\"e", ""), CsvHistoryRepository.parseCsvLine("a,\"b,c\",\"d\"\"e\","));
        assertEquals(List.of("plain"), CsvHistoryRepository.parseCsvLine("plain"));
    }

    @Test
    void everyKindOfDamagedRowIsSkippedAndCounted() throws Exception {
        String good = "1,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00";
        Path file = fileWith(
                good,
                "",                                                  // blank line: ignored, not counted
                "2,easy,01/12/2026;10:00:00,Ann,Bob,,",              // 7 fields
                "0,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00",     // id below 1
                "x,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00",     // id not a number
                "3,easy,2026-12-01 10:00,Ann,Bob,,,00:10:00",        // wrong timestamp format
                "4,easy,01/12/2026;10:00:00,Ann,Bob,,,00:61:00",     // 61 minutes
                "5,easy,01/12/2026;10:00:00,Ann,Bob,,,00:00:60",     // 60 seconds
                "6,easy,01/12/2026;10:00:00,Ann,Bob,,,-1:00:00",     // negative hours
                "7,easy,01/12/2026;10:00:00,Ann,Bob,,,10:00",        // not HH:MM:SS
                "8,easy,01/12/2026;10:00:00,AVeryLongNameOfMoreThan20,Bob,,,00:10:00", // name too long
                "9,impossible,01/12/2026;10:00:00,Ann,Bob,,,00:10:00");                // unknown level
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        assertEquals(1, repo.findAll().size(), "only the good row is read");
        assertEquals(10, repo.skippedRows(), "each damaged row is counted, the blank line is not");
    }

    @Test
    void theWriterRefusesRankingsTheCourseFileCannotHold() throws Exception {
        CsvHistoryRepository repo = new CsvHistoryRepository(fileWith());
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(1, "Ann"), p(1, "Bob"))),
                "two players in first place");
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(1, "Ann"), p(5, "Bob"))),
                "place 5");
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(0, "Ann"), p(1, "Bob"))),
                "place 0");
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(1, "Ann"))),
                "a second place is required");
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(2, "Ann"), p(3, "Bob"))),
                "a first place is required");
        assertThrows(IllegalArgumentException.class, () -> repo.save(record(-1, p(1, "Ann"), p(2, "Bob"))),
                "negative duration");
        for (String bad : new String[] {"A,B", "Say \"hi\"", "two\nlines", "two\rlines", " ", "TwentyOneCharactersXX"}) {
            assertThrows(IllegalArgumentException.class, () -> repo.save(record(10, p(1, bad), p(2, "Bob"))),
                    "name refused: " + bad);
        }
        assertEquals(0, repo.findAll().size(), "nothing was written");
    }

    @Test
    void theNextIdFollowsTheHighestReadableIdAndAMissingLineBreakIsAdded() throws Exception {
        Path file = Files.createTempDirectory("eduludo-csv").resolve("history.csv");
        Files.writeString(file, CsvHistoryRepository.HEADER + "\n"
                + "7,easy,01/12/2026;10:00:00,Ann,Bob,,,00:10:00\n"
                + "\n"
                + "x,damaged\n"
                + "3,easy,01/12/2026;11:00:00,Ann,Bob,,,00:10:00", StandardCharsets.UTF_8); // no line break at the end
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        repo.save(record(3725, p(1, "Cy"), p(2, "Dee"), p(3, "Eve")));
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertEquals("3,easy,01/12/2026;11:00:00,Ann,Bob,,,00:10:00", lines.get(4), "the old last row is intact");
        assertEquals("8,easy,01/12/2026;10:00:00,Cy,Dee,Eve,,01:02:05", lines.get(5), "id 8 after 7, H:M:S written");
    }
}
