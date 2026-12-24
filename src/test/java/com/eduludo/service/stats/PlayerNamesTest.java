package com.eduludo.service.stats;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.GameRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Setup treats "Dana" and "dana" as the same name, so the statistics count them as one player. */
class PlayerNamesTest {

    private static GameRecord game(int day, String first, String second) {
        return new GameRecord("g" + day, LocalDateTime.of(2026, 11, day, 10, 0), Difficulty.EASY, 600 + day,
                List.of(new GameRecord.RankedPlayer(1, first, null, false),
                        new GameRecord.RankedPlayer(2, second, null, false)));
    }

    @Test
    void namesThatDifferOnlyInCapitalLettersAreOnePlayer() {
        // newest first, as the history returns them
        List<GameRecord> games = List.of(game(22, "Dana", "Eli"), game(21, "dana", "Eli"), game(20, "Eli", " DANA "));
        List<PlayerStandingsReport.Row> rows = new PlayerStandingsReport(null).build(games);

        assertEquals(2, rows.size(), rows.toString());
        PlayerStandingsReport.Row dana = rows.get(0);
        assertEquals("Dana", dana.player(), "shown with the spelling of the newest game");
        assertEquals(3, dana.games());
        assertEquals(2, dana.wins());
    }
}
