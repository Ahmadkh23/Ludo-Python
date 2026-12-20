package com.eduludo.Controller;

import com.eduludo.Model.Difficulty;
import com.eduludo.Model.Game;
import com.eduludo.Model.PlayerColor;
import com.eduludo.View.MainFrame;
import com.eduludo.View.Prompter;
import com.eduludo.persistence.SaveFolder;
import com.eduludo.persistence.SaveSlots;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.security.AuthService;
import com.eduludo.service.QuestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Random;

import static com.eduludo.Controller.Fakes.onEdt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS FR-11.3 and FR-11.4: at least 10 saves, newest first, confirmed delete, damaged saves kept unchanged. */
class SavedGamesListTest {

    private final Fakes.Window window = new Fakes.Window();
    private final Fakes.Prompts prompts = new Fakes.Prompts();
    private QuestionService questions;
    private Path dir;
    private SaveFolder folder;
    private AppController app;

    @BeforeEach
    void setUp() throws Exception {
        dir = Files.createTempDirectory("saves");
        AuthService auth = new AuthService(dir.resolve("admin.properties"), Clock.systemUTC(), 1000);
        questions = new QuestionService(new Fakes.Questions(), auth, new Random(1));
        folder = new SaveFolder(dir.resolve("saves"), dir.resolve("saved-game.json"));
        onEdt(() -> {
            app = new AppController(questions, auth, new Fakes.History(), folder, onClose -> {
                window.onClose = onClose;
                return window;
            }, prompts);
            app.show();
        });
    }

    private Game game(String first) {
        return Game.builder().difficulty(Difficulty.EASY).questions(questions).random(new Random(4))
                .addPlayer(first, PlayerColor.RED, false).addPlayer("Bob", PlayerColor.GREEN, false).build();
    }

    private void saveNewGame(String first) {
        folder.newSlot().save(game(first).createSnapshot());
    }

    @Test
    @DisplayName("FR-11.3 twelve games are all kept, newest first")
    void twelveSavesAreKeptNewestFirst() {
        for (int i = 1; i <= 12; i++) {
            saveNewGame("P" + i);
        }
        List<SaveSlots.Entry> all = folder.list();
        assertEquals(12, all.size(), "at least 10 saves are kept");
        assertEquals("P12", all.get(0).snapshot().orElseThrow().players().get(0).name(), "newest first");
        assertEquals("P1", all.get(11).snapshot().orElseThrow().players().get(0).name());
    }

    @Test
    @DisplayName("FR-11.3 saving a slot again replaces it instead of adding a save")
    void savingTheSameGameAgainReplacesItsSave() {
        SavedGameRepository slot = folder.newSlot();
        assertFalse(slot.exists(), "a new slot is empty");
        slot.save(game("Ann").createSnapshot());
        slot.save(game("Ann").createSnapshot());
        assertEquals(1, folder.list().size());
    }

    @Test
    @DisplayName("FR-11.3 a game that is saved again moves to the top of the list")
    void aGameSavedAgainMovesToTheTop() throws Exception {
        saveNewGame("Older");
        saveNewGame("Newer");
        List<SaveSlots.Entry> before = folder.list();
        String olderId = before.get(1).id();
        // Both saves are an hour old, the older one a minute older.
        Path saves = dir.resolve("saves");
        long now = System.currentTimeMillis();
        Files.setLastModifiedTime(saves.resolve(olderId), java.nio.file.attribute.FileTime.fromMillis(now - 3_660_000));
        Files.setLastModifiedTime(saves.resolve(before.get(0).id()), java.nio.file.attribute.FileTime.fromMillis(now - 3_600_000));
        assertEquals("Newer", folder.list().get(0).snapshot().orElseThrow().players().get(0).name());
        folder.slot(olderId).save(game("Older").createSnapshot());   // the resumed game is saved again
        List<SaveSlots.Entry> after = folder.list();
        assertEquals(olderId, after.get(0).id(), "the save made last is first");
        assertTrue(after.get(0).lastSaved().isAfter(after.get(1).lastSaved()), "the list shows the time of the last save");
        assertEquals(2, after.size(), "saving again does not add a save");
    }

    @Test
    @DisplayName("FR-11.3 the player picks a save from the list and it is resumed")
    void thePlayerPicksASaveFromTheList() {
        saveNewGame("Old");
        saveNewGame("New");
        prompts.saveAnswers.add(new Prompter.SaveChoice(1, false));
        onEdt(app::resumeGame);
        assertEquals(2, prompts.saveRows.get(0).size());
        assertTrue(prompts.saveRows.get(0).get(0).contains("New"), "newest first: " + prompts.saveRows.get(0));
        assertEquals(MainFrame.GAME, window.shown);
        onEdt(app::gameQuit);
        assertEquals(2, folder.list().size(), "both saves are kept while the resumed game was only left");
    }

    @Test
    @DisplayName("FR-11.3 a single save is listed too and can be deleted after a confirmation")
    void aSingleSaveCanBeDeleted() {
        saveNewGame("Only");
        prompts.saveAnswers.add(new Prompter.SaveChoice(0, true));
        prompts.confirmAnswers.add(true);
        onEdt(app::resumeGame);
        assertEquals(1, prompts.saveRows.get(0).size(), "the list is shown for one save");
        assertTrue(folder.list().isEmpty(), "deleted after Yes");
        assertEquals(MainFrame.START, window.shown);
    }

    @Test
    @DisplayName("FR-11.3 a save is deleted only after the player confirms")
    void deletingNeedsAConfirmation() {
        saveNewGame("A");
        saveNewGame("B");
        saveNewGame("C");
        prompts.saveAnswers.add(new Prompter.SaveChoice(0, true));
        prompts.confirmAnswers.add(false);                       // No: nothing deleted
        prompts.saveAnswers.add(new Prompter.SaveChoice(0, true));
        prompts.confirmAnswers.add(true);                        // Yes: C is deleted
        onEdt(app::resumeGame);                                  // then the list again: Cancel
        assertEquals(2, folder.list().size());
        assertEquals("B", folder.list().get(0).snapshot().orElseThrow().players().get(0).name());
        assertTrue(prompts.shown.stream().anyMatch(s -> s.startsWith("confirm: Delete this saved game?")));
        assertEquals(MainFrame.START, window.shown);
    }

    @Test
    @DisplayName("FR-11.3 a damaged save is shown as \"Cannot be loaded\" and the file is kept unchanged")
    void aDamagedSaveIsListedAndKept() throws Exception {
        saveNewGame("A");
        Path broken = dir.resolve("saves").resolve("save-20990101-000000-000.json");
        Files.writeString(broken, "{ not json");
        assertFalse(folder.list().get(0).loadable());
        onEdt(app::resumeGame);                                  // Cancel
        assertTrue(prompts.saveRows.get(0).get(0).endsWith("Cannot be loaded"), prompts.saveRows.get(0).get(0));
        assertEquals("{ not json", Files.readString(broken), "kept unchanged");
    }

    @Test
    @DisplayName("FR-11.3 the save of the previous version is moved into the list")
    void theIterationTwoSaveIsMovedIn() throws Exception {
        Path old = dir.resolve("old").resolve("saved-game.json");
        new com.eduludo.persistence.JsonSavedGameRepository(old).save(game("Legacy").createSnapshot());
        SaveFolder moved = new SaveFolder(dir.resolve("old-saves"), old);
        assertFalse(Files.exists(old));
        assertEquals("Legacy", moved.list().get(0).snapshot().orElseThrow().players().get(0).name());
    }
}
