package com.eduludo.Model;

import com.eduludo.Model.ai.ComputerPlayer;
import com.eduludo.persistence.JsonSavedGameRepository;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Random;
import java.util.function.LongSupplier;

import static com.eduludo.Observed.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static com.eduludo.Observed.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Iteration 2, F1: save and resume (Memento pattern) - Game is the originator, GameSnapshot the memento. */
class GameSnapshotTest {

    private static final QuestionProvider QUESTIONS =
            level -> new Question(1, level, "Topic", "Question", List.of("a", "b", "c", "d"), 0);

    private final long[] now = {1_700_000_000_000L};
    private final LongSupplier clock = () -> now[0];

    private Game newGame(Difficulty level, long seed) {
        return Game.builder().difficulty(level).questions(QUESTIONS).random(new Random(seed)).clock(clock)
                .addPlayer("Alice", PlayerColor.RED, false)
                .addPlayer("Bob", PlayerColor.GREEN, true)
                .addPlayer("Carol", PlayerColor.BLUE, false)
                .build();
    }

    /** Plays whole actions with the computer player until {@code actions} were made, stopping between turns. */
    private static void play(Game game, ComputerPlayer ai, int actions) {
        for (int i = 0; i < actions || game.phase() != Phase.WAITING_FOR_ROLL; i++) {
            if (game.isOver()) {
                return;
            }
            switch (game.phase()) {
                case WAITING_FOR_ROLL -> game.roll();
                case CHOOSING_MOVE -> game.choose(ai.chooseMove(game));
                case ANSWERING_QUESTION -> game.answer(ai.chooseAnswer(game.pendingQuestion()));
                case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
                default -> throw new IllegalStateException("unexpected phase " + game.phase());
            }
        }
    }

    @Test
    @DisplayName("JU-M-01 a restored game has exactly the state that was saved")
    void aRestoredGameHasExactlyTheStateThatWasSaved() {
        Game game = newGame(Difficulty.MEDIUM, 11);
        play(game, new ComputerPlayer(new Random(5)), 120);
        now[0] += 95_000;
        GameSnapshot saved = game.createSnapshot();

        now[0] += 3_600_000; // the players come back an hour later
        Game resumed = Game.restore(saved, QUESTIONS, new Random(1), clock);

        assertEquals(saved, resumed.createSnapshot(), "same pieces, board, turn, flags and play time");
        assertTrue(resumed.isResumed(), "marked as resumed");
        assertEquals(game.currentPlayer().name(), resumed.currentPlayer().name(), "same player to roll");
        for (Square s : game.board().squares()) {
            Square r = resumed.board().square(s.cell());
            assertEquals(s.type(), r.type(), "same square type at " + s.cell());
            assertEquals(s.questionLevel(), r.questionLevel(), "same question level at " + s.cell());
        }
    }

    @Test
    @DisplayName("JU-M-02 the timer continues from the saved play time and the start date is kept")
    void theTimerContinuesFromTheSavedPlayTimeAndTheStartDateIsKept() {
        Game game = newGame(Difficulty.EASY, 3);
        now[0] += 125_000;
        GameSnapshot saved = game.createSnapshot();
        assertEquals(125, saved.elapsedSeconds(), "play time saved");

        now[0] += 86_400_000; // resumed the next day
        Game resumed = Game.restore(saved, null, new Random(1), clock);
        assertEquals(125, resumed.elapsedSeconds(), "the pause does not count");
        now[0] += 10_000;
        assertEquals(135, resumed.elapsedSeconds(), "and the timer runs on");
        assertEquals(saved.startedAtMillis(), resumed.createSnapshot().startedAtMillis(), "original start kept");
    }

    @Test
    @DisplayName("JU-M-03 a game can only be saved between turns")
    void aGameCanOnlyBeSavedBetweenTurns() {
        Game game = Game.builder().board(BoardFactory.createLayout(Difficulty.EASY))
                .normalDie(new ScriptedDice(6, "Normal").then(6)).clock(clock)
                .addPlayer("Alice", PlayerColor.RED, false).addPlayer("Bob", PlayerColor.GREEN, false).build();
        assertTrue(game.canSave(), "before the roll");
        game.roll();
        assertEquals(Phase.CHOOSING_MOVE, game.phase(), "a 6 gives a move");
        assertFalse(game.canSave(), "not in the middle of a turn");
        assertThrows(IllegalStateException.class, game::createSnapshot, "snapshot refused mid-turn");
    }

    @Test
    @DisplayName("JU-M-04 a resumed game can be played to the end")
    void aResumedGameCanBePlayedToTheEnd() {
        Game game = newGame(Difficulty.HARD, 21);
        ComputerPlayer ai = new ComputerPlayer(new Random(8));
        play(game, ai, 200);
        Game resumed = Game.restore(game.createSnapshot(), QUESTIONS, new Random(2), clock);
        play(resumed, ai, 200_000);
        assertTrue(resumed.isOver(), "the resumed game reaches game over");
        assertEquals(3, resumed.toRecord().ranking().size(), "everyone is ranked");
    }

    @Test
    @DisplayName("JU-M-05 finished players and their order are restored")
    void finishedPlayersAndTheirOrderAreRestored() {
        Game game = newGame(Difficulty.EASY, 4);
        GameSnapshot base = game.createSnapshot();
        int finish = game.board().finishIndex();
        List<GameSnapshot.PlayerState> seats = new ArrayList<>(base.players());
        GameSnapshot.PlayerState first = seats.get(0);
        seats.set(0, new GameSnapshot.PlayerState(first.name(), first.color(), first.computer(), false,
                List.of(finish, finish, finish, finish)));
        GameSnapshot.PlayerState second = seats.get(1);
        seats.set(1, new GameSnapshot.PlayerState(second.name(), second.color(), second.computer(), true,
                List.of(-1, 0, 5, finish)));
        GameSnapshot edited = new GameSnapshot(1, base.difficulty(), base.startedAtMillis(), 60, 1, 2, true, false,
                false, seats, List.of(first.color()), base.specialSquares());

        Game resumed = Game.restore(edited, null, new Random(1), clock);
        assertEquals(List.of(resumed.players().get(0)), resumed.finishOrder(), "finishing order");
        assertEquals(1, resumed.players().indexOf(resumed.currentPlayer()), "current player");
        assertEquals(2, resumed.consecutiveSixes(), "sixes in a row");
        assertTrue(resumed.players().get(1).isSkipNextTurn(), "lost turn kept");
        assertEquals(5, resumed.players().get(1).piece(3).position(), "piece position");
    }

    @Test
    @DisplayName("JU-M-06 a damaged snapshot is refused")
    void aDamagedSnapshotIsRefused() {
        Game game = newGame(Difficulty.MEDIUM, 9);
        GameSnapshot ok = game.createSnapshot();

        GameSnapshot wrongVersion = new GameSnapshot(99, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), ok.finishOrder(), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(wrongVersion, QUESTIONS, new Random(), clock), "unknown version");

        Cell start = game.board().path(PlayerColor.RED).get(0);
        List<GameSnapshot.SpecialSquare> onStart = new ArrayList<>(ok.specialSquares());
        onStart.add(new GameSnapshot.SpecialSquare(start.row(), start.col(), SquareType.SAFE, null));
        GameSnapshot badSquare = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), ok.finishOrder(), onStart);
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(badSquare, QUESTIONS, new Random(), clock), "special square on a START square");

        GameSnapshot notFinished = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, ok.players(), List.of(PlayerColor.RED), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(notFinished, QUESTIONS, new Random(), clock), "finish order without finished pieces");

        GameSnapshot.PlayerState p = ok.players().get(0);
        List<GameSnapshot.PlayerState> farAway = new ArrayList<>(ok.players());
        farAway.set(0, new GameSnapshot.PlayerState(p.name(), p.color(), p.computer(), false, List.of(-1, -1, -1, 9999)));
        GameSnapshot badPosition = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false,
                false, farAway, ok.finishOrder(), ok.specialSquares());
        assertThrows(IllegalArgumentException.class,
                () -> Game.restore(badPosition, QUESTIONS, new Random(), clock), "position beyond the finish");

        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot(1, Difficulty.EASY, 0, 0, 5, 0, false,
                false, false, ok.players(), List.of(), List.of()), "current player out of range");
        assertThrows(IllegalArgumentException.class,
                () -> new GameSnapshot.SpecialSquare(1, 1, SquareType.QUESTION, null), "question without level");
        assertThrows(IllegalArgumentException.class,
                () -> new GameSnapshot.SpecialSquare(1, 1, SquareType.START, null), "START is never random");
    }

    @Test
    @DisplayName("JU-M-07 the snapshot is a copy that later moves do not change")
    void theSnapshotIsACopyThatLaterMovesDoNotChange() {
        Game game = newGame(Difficulty.EASY, 2);
        GameSnapshot saved = game.createSnapshot();
        play(game, new ComputerPlayer(new Random(4)), 60);
        assertNotEquals(saved, game.createSnapshot(), "the game moved on");
        Game resumed = Game.restore(saved, null, new Random(1), clock);
        assertEquals(saved.players(), resumed.createSnapshot().players(), "the memento kept the old positions");
    }

    @Test
    @DisplayName("JU-M-08 the start message says the game was resumed")
    void theStartMessageSaysTheGameWasResumed() {
        Game game = newGame(Difficulty.EASY, 5);
        Game resumed = Game.restore(game.createSnapshot(), null, new Random(1), clock);
        List<String> log = new ArrayList<>();
        resumed.addListener((g, e) -> log.add(e.message()));
        resumed.start();
        com.eduludo.Observed.record(log.get(0));
        assertTrue(log.get(0).startsWith("Saved game resumed"), log.get(0));
    }

    @Test
    @DisplayName("JU-M-09 the computer level is saved and resumed")
    void theComputerLevelIsSavedAndResumed() {
        Game game = Game.builder().difficulty(Difficulty.MEDIUM).aiLevel(com.eduludo.Model.ai.AiLevel.EASY)
                .questions(QUESTIONS).random(new Random(3)).clock(clock)
                .addPlayer("Alice", PlayerColor.RED, false).addPlayer("Computer-Green", PlayerColor.GREEN, true)
                .build();
        GameSnapshot saved = game.createSnapshot();
        assertEquals(com.eduludo.Model.ai.AiLevel.EASY, saved.aiLevel(), "in the memento");
        assertEquals(com.eduludo.Model.ai.AiLevel.EASY, Game.restore(saved, QUESTIONS, new Random(1), clock).aiLevel(),
                "the resumed computer plays at the same level");
    }

    @Test
    @DisplayName("JU-M-10 a snapshot without a computer level resumes at Medium")
    void aSnapshotWithoutAComputerLevelResumesAtMedium() {
        GameSnapshot ok = newGame(Difficulty.EASY, 1).createSnapshot();
        GameSnapshot old = new GameSnapshot(1, ok.difficulty(), ok.startedAtMillis(), 0, 0, 0, false, false, false,
                ok.players(), ok.finishOrder(), ok.specialSquares());
        assertEquals(com.eduludo.Model.ai.AiLevel.MEDIUM, old.aiLevel(), "files saved in Iteration 2 have no level");
    }

    @Test
    @DisplayName("JU-M-11 several missed turns are saved and resumed")
    void severalMissedTurnsAreSavedAndResumed() {
        Game game = newGame(Difficulty.EASY, 6);
        game.surpriseLoseNextTurn(game.players().get(2));
        game.surpriseLoseNextTurn(game.players().get(2));
        Game resumed = Game.restore(game.createSnapshot(), QUESTIONS, new Random(1), clock);
        assertEquals(2, resumed.players().get(2).turnsToMiss(), "both missed turns are still owed");
        assertEquals(0, resumed.players().get(0).turnsToMiss(), "the other players miss nothing");
    }

    @Test
    @DisplayName("JU-M-12 negative play time and a wrong number of players are refused")
    void negativePlayTimeAndAWrongNumberOfPlayersAreRefused() {
        GameSnapshot ok = newGame(Difficulty.EASY, 1).createSnapshot();
        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot(1, Difficulty.EASY, 0, -1, 0, 0, false,
                false, false, ok.players(), List.of(), List.of()), "negative play time");
        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot(1, Difficulty.EASY, 0, 0, 0, 0, false,
                false, false, ok.players().subList(0, 1), List.of(), List.of()), "one player only");
        assertThrows(IllegalArgumentException.class, () -> new GameSnapshot.PlayerState("A", PlayerColor.RED, false,
                false, List.of(-1, -1, -1)), "three pieces");
    }

    // ------------------------------------------------------------ no repeated questions after resume (FR-5.2)

    private static List<Question> bank() {
        List<Question> list = new ArrayList<>();
        int id = 1;
        for (QuestionLevel level : QuestionLevel.values()) {
            for (int i = 0; i < 10; i++, id++) {
                list.add(new Question(id, level, "Topic", "Question " + id, List.of("a", "b", "c", "d"), 0));
            }
        }
        return list;
    }

    /** A new service over the same bank, as when the program is started again. */
    private static QuestionService noRepeatService(long seed) throws IOException {
        List<Question> stored = bank();
        QuestionRepository repo = new QuestionRepository() {
            @Override
            public List<Question> loadAll() {
                return new ArrayList<>(stored);
            }

            @Override
            public void saveAll(List<Question> questions) {
                stored.clear();
                stored.addAll(questions);
            }
        };
        AuthService auth = new AuthService(Files.createTempDirectory("norepeat").resolve("admin.properties"),
                Clock.systemUTC(), 1000);
        return new QuestionService(repo, auth, new Random(seed));
    }

    @Test
    @DisplayName("JU-M-13 questions asked before saving are not asked again after resuming in a new program run")
    void questionsAskedBeforeSavingAreNotAskedAgainAfterResume() throws IOException {
        QuestionService before = noRepeatService(1);
        Game game = Game.builder().difficulty(Difficulty.HARD).questions(before).random(new Random(7))
                .addPlayer("Ann", PlayerColor.RED, true).addPlayer("Ben", PlayerColor.GREEN, true).build();
        ComputerPlayer ai = new ComputerPlayer(new Random(3));
        List<Integer> askedBefore = new ArrayList<>();
        while (askedBefore.size() < 4) {
            questionStep(game, ai, askedBefore);
        }
        while (game.phase() != Phase.WAITING_FOR_ROLL) {
            questionStep(game, ai, askedBefore);
        }
        assertEquals(askedBefore, game.askedQuestionIds(), "the game keeps the ids it asked, in order");

        Path file = Files.createTempDirectory("norepeat").resolve("saved-game.json");
        new JsonSavedGameRepository(file).save(game.createSnapshot());
        GameSnapshot loaded = new JsonSavedGameRepository(file).load().orElseThrow();
        assertEquals(askedBefore, loaded.askedQuestionIds(), "the asked ids are in the save file");

        QuestionService after = noRepeatService(1); // same seed: without the fix it would deal the same questions again
        Game resumed = Game.restore(loaded, after, new Random(8), System::currentTimeMillis);
        List<Integer> askedAfter = new ArrayList<>();
        while (askedAfter.size() < 6 && !resumed.isOver()) {
            questionStep(resumed, ai, askedAfter);
        }
        Set<Integer> repeated = new LinkedHashSet<>(askedAfter);
        repeated.retainAll(askedBefore);
        assertEquals(Set.of(), repeated, "no question asked before the save was asked again after resuming");
    }

    private static void questionStep(Game game, ComputerPlayer ai, List<Integer> asked) {
        switch (game.phase()) {
            case WAITING_FOR_ROLL -> game.roll();
            case CHOOSING_MOVE -> game.choose(ai.chooseMove(game));
            case ANSWERING_QUESTION -> {
                asked.add(game.pendingQuestion().id());
                game.answer(ai.chooseAnswer(game.pendingQuestion()));
            }
            case CHOOSING_OPPONENT -> game.chooseOpponentPiece(ai.chooseOpponentPiece(game));
            default -> throw new IllegalStateException("unexpected phase " + game.phase());
        }
    }

    @Test
    @DisplayName("JU-M-14 the service skips asked ids and starts a new round only when a level is used up")
    void theServiceSkipsAskedIdsAndStartsANewRoundWhenALevelIsUsedUp() throws IOException {
        QuestionService s = noRepeatService(2);
        Set<Integer> asked = new LinkedHashSet<>(List.of(1, 2, 3, 4, 5, 6, 7, 8)); // easy ids are 1-10
        Set<Integer> got = new HashSet<>();
        got.add(s.draw(QuestionLevel.EASY, asked).id());
        got.add(s.draw(QuestionLevel.EASY, asked).id());
        assertEquals(Set.of(9, 10), got, "only the two easy questions not asked yet");
        assertEquals(10, asked.size(), "both were added to the asked ids");

        Question next = s.draw(QuestionLevel.EASY, asked);
        assertEquals(QuestionLevel.EASY, next.level(), "a new round of easy questions starts");
        assertEquals(Set.of(next.id()), asked, "the used-up level was cleared, then the new id added");
        assertFalse(asked.contains(11), "medium ids are untouched");
    }

    @Test
    @DisplayName("JU-M-15 a save file from before this change (no asked list) still loads, with nothing asked")
    void anOlderSaveWithoutTheListStillLoads() throws IOException {
        Path file = Files.createTempDirectory("norepeat").resolve("saved-game.json");
        Game game = Game.builder().difficulty(Difficulty.EASY).questions(noRepeatService(1)).random(new Random(1))
                .addPlayer("Ann", PlayerColor.RED, false).addPlayer("Ben", PlayerColor.GREEN, false).build();
        new JsonSavedGameRepository(file).save(game.createSnapshot());
        String json = Files.readString(file);
        assertTrue(json.contains("askedQuestionIds"), "new saves write the list");
        Files.writeString(file, json.replaceAll(",?\\s*\"askedQuestionIds\"\\s*:\\s*\\[[^\\]]*\\]", ""));
        GameSnapshot old = new JsonSavedGameRepository(file).load().orElseThrow();
        assertEquals(List.of(), old.askedQuestionIds(), "an old save resumes with no asked questions");
    }
}
