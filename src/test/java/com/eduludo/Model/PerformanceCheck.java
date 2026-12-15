package com.eduludo.Model;

import com.eduludo.Model.ai.AiLevel;
import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.View.HistoryPanel;
import com.eduludo.persistence.CsvHistoryRepository;
import com.eduludo.service.stats.StatisticsReport;
import com.eduludo.service.stats.StatisticsService;

import javax.swing.SwingUtilities;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Measures the SRS performance targets that can be measured without a person (NFR-02, NFR-03, NFR-04), 10 times
 * each as the SRS asks ("at least 9 of 10 measurements shall meet it"). Prints one line per target.
 */
public final class PerformanceCheck {

    private PerformanceCheck() {
    }

    public static void main(String[] args) throws Exception {
        // NFR-03: the board is generated within 2 seconds (hard board, the largest).
        long[] board = new long[10];
        for (int i = 0; i < 10; i++) {
            long t = System.nanoTime();
            BoardFactory.create(Difficulty.HARD, new Random(i));
            board[i] = (System.nanoTime() - t) / 1_000_000;
        }
        report("NFR-03 hard board generated (ms, target <= 2000)", board, 2000);

        // NFR-03: a response to a roll begins within 0.2 s (model work of one roll and move).
        long[] roll = new long[10];
        for (int i = 0; i < 10; i++) {
            Game g = fourComputers(i);
            ComputerPlayer ai = new ComputerPlayer(new Random(i), AiLevel.HARD);
            long worst = 0;
            for (int n = 0; n < 200 && !g.isOver(); n++) {
                long t = System.nanoTime();
                act(g, ai);
                worst = Math.max(worst, System.nanoTime() - t);
            }
            roll[i] = worst / 1_000_000;
        }
        report("NFR-03 slowest game action of 200 (ms, target <= 200)", roll, 200);

        // NFR-02: memory use during a complete 4-player hard game stays under 512 MB.
        long[] memory = new long[10];
        Runtime rt = Runtime.getRuntime();
        for (int i = 0; i < 10; i++) {
            Game g = fourComputers(100 + i);
            ComputerPlayer ai = new ComputerPlayer(new Random(i), AiLevel.HARD);
            long peak = 0;
            while (!g.isOver()) {
                act(g, ai);
                peak = Math.max(peak, rt.totalMemory() - rt.freeMemory());
            }
            memory[i] = peak / (1024 * 1024);
        }
        report("NFR-02 heap used during a complete 4-player hard game (MB, target <= 512)", memory, 512);

        // NFR-04: History and Statistics open within 2 s for a file of 10,000 records.
        Path file = Files.createTempDirectory("eduludo-perf").resolve("history.csv");
        StringBuilder csv = new StringBuilder("gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,"
                + "2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)\n");
        String[] names = {"Dana", "Omar", "Kasem", "Ahmad", "Mohamad", "Lina", "Rami", "Sara"};
        String[] levels = {"easy", "medium", "hard"};
        for (int i = 1; i <= 10_000; i++) {
            csv.append(i).append(',').append(levels[i % 3]).append(",0").append(1 + i % 9).append("/12/2026;1")
                    .append(i % 10).append(":00:00,").append(names[i % 8]).append(',').append(names[(i + 3) % 8])
                    .append(',').append(names[(i + 5) % 8]).append(",,00:").append(10 + i % 40).append(":00\n");
        }
        Files.writeString(file, csv, StandardCharsets.UTF_8);
        CsvHistoryRepository repo = new CsvHistoryRepository(file);
        long[] history = new long[10];
        long[] stats = new long[10];
        for (int i = 0; i < 10; i++) {
            long t = System.nanoTime();
            List<GameRecord> all = repo.findAll();
            HistoryPanel[] panel = new HistoryPanel[1];
            SwingUtilities.invokeAndWait(() -> {
                panel[0] = new HistoryPanel(() -> { });
                panel[0].setRecords(all);
            });
            history[i] = (System.nanoTime() - t) / 1_000_000;
            t = System.nanoTime();
            StatisticsService service = new StatisticsService(repo);
            List<GameRecord> games = service.games();
            for (StatisticsReport<?> r : service.reports(null)) {
                r.build(games);
            }
            service.overview(games, null);
            stats[i] = (System.nanoTime() - t) / 1_000_000;
            if (all.size() != 10_000) {
                throw new IllegalStateException("expected 10,000 records, read " + all.size());
            }
        }
        report("NFR-04 History with 10,000 records read and shown (ms, target <= 2000)", history, 2000);
        report("NFR-04 Statistics of 10,000 records computed (ms, target <= 2000)", stats, 2000);
        System.exit(0);
    }

    private static Game fourComputers(long seed) {
        Random rng = new Random(seed);
        return Game.builder().difficulty(Difficulty.HARD).random(rng).aiLevel(AiLevel.HARD)
                .questions(level -> new Question(1, level, "t", "q", List.of("a", "b", "c", "d"), 0))
                .addPlayer("A", PlayerColor.RED, true).addPlayer("B", PlayerColor.GREEN, true)
                .addPlayer("C", PlayerColor.YELLOW, true).addPlayer("D", PlayerColor.BLUE, true).build();
    }

    private static void act(Game g, ComputerPlayer ai) {
        switch (g.phase()) {
            case WAITING_FOR_ROLL -> g.roll();
            case CHOOSING_MOVE -> g.choose(ai.chooseMove(g));
            case ANSWERING_QUESTION -> g.answer(ai.chooseAnswer(g.pendingQuestion()));
            case CHOOSING_OPPONENT -> g.chooseOpponentPiece(ai.chooseOpponentPiece(g));
            default -> { }
        }
    }

    private static void report(String what, long[] values, long target) {
        long met = Arrays.stream(values).filter(v -> v <= target).count();
        System.out.println(what + ": " + Arrays.toString(values) + " max " + Arrays.stream(values).max().orElse(0)
                + " -> " + met + "/10 within target " + (met >= 9 ? "PASS" : "FAIL"));
    }
}
