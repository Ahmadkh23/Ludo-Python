package com.eduludo.Model;

import com.eduludo.persistence.JsonSavedGameRepository;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bonus feature: one 50:50 per person and an optional time limit per question. */
class QuestionHelpTest {

    private static final QuestionProvider QUESTIONS =
            level -> new Question(1, level, "Topic", "Question", List.of("a", "b", "c", "d"), 2);

    private static Game game(QuestionHelp help, boolean computer) {
        return Game.builder().difficulty(Difficulty.HARD).questions(QUESTIONS).random(new Random(4)).questionHelp(help)
                .addPlayer("Ann", PlayerColor.RED, computer).addPlayer("Ben", PlayerColor.GREEN, computer).build();
    }

    /** Plays until a question is open for a player of the wanted colour (null = anyone). */
    private static void playToQuestion(Game g, PlayerColor wanted) {
        for (int i = 0; i < 100_000; i++) {
            if (g.phase() == Phase.ANSWERING_QUESTION && (wanted == null || g.currentPlayer().color() == wanted)) {
                return;
            }
            switch (g.phase()) {
                case WAITING_FOR_ROLL -> g.roll();
                case CHOOSING_MOVE -> g.choose(g.options().get(0));
                case ANSWERING_QUESTION -> g.answer(0);
                case CHOOSING_OPPONENT -> g.chooseOpponentPiece(g.opponentCandidates().get(0));
                default -> throw new AssertionError("the game ended without the question needed");
            }
        }
        throw new AssertionError("no question came up");
    }

    @Test
    void fiftyFiftyRemovesTwoWrongAnswersAndWorksOncePerPlayer() {
        Game g = game(new QuestionHelp(0, true), false);
        assertFalse(g.canUseFiftyFifty(), "only while a question is open");
        playToQuestion(g, PlayerColor.RED);
        List<Integer> gone = g.useFiftyFifty();
        assertEquals(2, gone.stream().distinct().count());
        assertFalse(gone.contains(2), "the correct answer stays");
        assertFalse(g.canUseFiftyFifty(), "Ann's only one is used");
        assertThrows(IllegalStateException.class, g::useFiftyFifty);
        assertTrue(g.answer(2), "the question is still open and can be answered");
        playToQuestion(g, PlayerColor.GREEN);
        assertTrue(g.canUseFiftyFifty(), "Ben still has his own");
    }

    @Test
    void withoutTheOptionAndForComputersThereIsNoFiftyFifty() {
        Game plain = game(QuestionHelp.NONE, false);
        playToQuestion(plain, null);
        assertFalse(plain.canUseFiftyFifty());
        assertEquals(0, plain.questionSeconds());
        Game computers = game(new QuestionHelp(0, true), true);
        playToQuestion(computers, null);
        assertFalse(computers.canUseFiftyFifty());
    }

    @Test
    void aSavedGameRemembersTheTimeLimitAndWhoUsedTheFiftyFifty() throws Exception {
        Game g = game(new QuestionHelp(30, true), false);
        playToQuestion(g, PlayerColor.RED);
        g.useFiftyFifty();
        while (!g.canSave()) {
            switch (g.phase()) {
                case CHOOSING_MOVE -> g.choose(g.options().get(0));
                case ANSWERING_QUESTION -> g.answer(0);
                case CHOOSING_OPPONENT -> g.chooseOpponentPiece(g.opponentCandidates().get(0));
                default -> throw new AssertionError(g.phase());
            }
        }
        Path file = Files.createTempDirectory("help").resolve("save.json");
        new JsonSavedGameRepository(file).save(g.createSnapshot());
        GameSnapshot loaded = new JsonSavedGameRepository(file).load().orElseThrow();
        assertEquals(new QuestionHelp(30, true, List.of(PlayerColor.RED)), loaded.questionHelp());
        Game resumed = Game.restore(loaded, QUESTIONS, new Random(9), System::currentTimeMillis);
        assertEquals(30, resumed.questionSeconds());
        playToQuestion(resumed, PlayerColor.RED);
        assertFalse(resumed.canUseFiftyFifty(), "resuming does not give a second 50:50");

        String json = Files.readString(file);
        String old = json.replaceAll("(?s),\\s*\"questionHelp\"\\s*:\\s*\\{.*?\\}", "");
        assertFalse(old.contains("questionHelp"));
        Files.writeString(file, old);
        assertEquals(QuestionHelp.NONE, new JsonSavedGameRepository(file).load().orElseThrow().questionHelp(),
                "a save from before the extras still loads");
    }

    @Test
    void badTimeLimitsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new QuestionHelp(-1, false));
        assertThrows(IllegalArgumentException.class, () -> new QuestionHelp(QuestionHelp.MAX_SECONDS + 1, false));
    }
}
