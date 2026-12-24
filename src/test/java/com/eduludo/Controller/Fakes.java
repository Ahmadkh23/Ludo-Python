package com.eduludo.Controller;

import com.eduludo.Model.GameRecord;
import com.eduludo.Model.GameSnapshot;
import com.eduludo.Model.Question;
import com.eduludo.persistence.HistoryRepository;
import com.eduludo.persistence.QuestionJson;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.persistence.SavedGameRepository;
import com.eduludo.View.AppWindow;
import com.eduludo.View.Prompter;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Test doubles for the controller tests: a window without a screen, scripted dialogs and in-memory storage. */
final class Fakes {

    private Fakes() {
    }

    /** Runs on the Swing thread, as the real controllers do, and rethrows any failure. */
    static void onEdt(Runnable action) {
        try {
            SwingUtilities.invokeAndWait(action);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException r) {
                throw r;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** The questions shipped with the game. */
    static List<Question> defaultQuestions() {
        try (InputStream in = Fakes.class.getResourceAsStream("/com/eduludo/questions-default.json")) {
            return QuestionJson.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A window that only remembers which screen is shown. */
    static final class Window implements AppWindow {
        final Map<String, JPanel> screens = new HashMap<>();
        final JPanel component = new JPanel();
        String shown;
        boolean opened;
        Runnable onClose;

        @Override
        public void addScreen(String name, JPanel panel) {
            screens.put(name, panel);
        }

        @Override
        public void show(String name) {
            shown = name;
        }

        @Override
        public void open() {
            opened = true;
        }

        @Override
        public void close() {
            opened = false;
        }

        @Override
        public Component component() {
            return component;
        }
    }

    /** Dialogs that answer from a script and record what was shown. */
    static final class Prompts implements Prompter {
        final List<String> shown = new ArrayList<>();
        final Deque<Boolean> confirmAnswers = new ArrayDeque<>();
        final Deque<Question> editorAnswers = new ArrayDeque<>();
        final Deque<char[][]> passwordAnswers = new ArrayDeque<>();
        /** Answers for the saved-games list (FR-11.3); empty = Cancel. The rows shown are kept in saveRows. */
        final Deque<SaveChoice> saveAnswers = new ArrayDeque<>();
        final List<List<String>> saveRows = new ArrayList<>();
        /** With one save and no scripted answer, choose Resume (the list is shown for one save too). */
        boolean autoResumeSingleSave = true;

        @Override
        public SaveChoice chooseSave(Component parent, List<String> rows, List<Boolean> loadable) {
            saveRows.add(List.copyOf(rows));
            shown.add("saves: " + rows.size());
            if (saveAnswers.isEmpty() && rows.size() == 1 && autoResumeSingleSave) {
                return new SaveChoice(0, false); // a player with one save clicks Resume
            }
            return saveAnswers.poll();
        }
        /** Plays the login dialog: gets (create, attempt) and returns whether the dialog ended with success. */
        BiFunction<Boolean, Function<char[][], String>, Boolean> login = (create, attempt) -> false;

        @Override
        public void error(Component parent, String message) {
            shown.add("error: " + message);
        }

        @Override
        public void info(Component parent, String title, String message) {
            shown.add("info: " + message);
        }

        @Override
        public boolean confirm(Component parent, String title, String message) {
            shown.add("confirm: " + message);
            return !confirmAnswers.isEmpty() && confirmAnswers.removeFirst();
        }

        @Override
        public void rules(Component parent) {
            shown.add("rules");
        }

        @Override
        public boolean login(Component parent, boolean create, Function<char[][], String> attempt) {
            shown.add(create ? "login: create" : "login");
            return login.apply(create, attempt);
        }

        @Override
        public Question editQuestion(Component parent, Question existing) {
            shown.add("editor");
            return editorAnswers.pollFirst();
        }

        @Override
        public char[][] changePassword(Component parent) {
            shown.add("change password");
            return passwordAnswers.pollFirst();
        }

        boolean any(String start) {
            return shown.stream().anyMatch(s -> s.startsWith(start));
        }

        String last() {
            return shown.isEmpty() ? "" : shown.get(shown.size() - 1);
        }
    }

    /** A question store in memory that supports an owner and a reset, like the encrypted file. */
    static final class Questions implements QuestionRepository {
        List<Question> stored = new ArrayList<>(defaultQuestions());
        String owner;

        @Override
        public List<Question> loadAll() {
            return new ArrayList<>(stored);
        }

        @Override
        public void saveAll(List<Question> questions) {
            stored = new ArrayList<>(questions);
        }

        @Override
        public String owner() {
            return owner;
        }

        @Override
        public void setOwner(String ownerId) {
            owner = ownerId;
        }

        @Override
        public List<Question> resetToDefaults() {
            stored = new ArrayList<>(defaultQuestions());
            owner = null;
            return loadAll();
        }
    }

    /** Finished games in memory; can be made to fail like an unreadable file. */
    static final class History implements HistoryRepository {
        final List<GameRecord> games = new ArrayList<>();
        RuntimeException failure;
        int skipped;

        @Override
        public void save(GameRecord record) {
            games.add(record);
        }

        @Override
        public List<GameRecord> findAll() {
            if (failure != null) {
                throw failure;
            }
            return new ArrayList<>(games);
        }

        @Override
        public int skippedRows() {
            return skipped;
        }
    }

    /** One saved game in memory; can be made damaged. */
    static final class Saves implements SavedGameRepository {
        GameSnapshot snapshot;
        boolean damaged;
        int deletes;

        @Override
        public void save(GameSnapshot s) {
            snapshot = s;
            damaged = false;
        }

        @Override
        public Optional<GameSnapshot> load() {
            if (damaged) {
                throw new IllegalArgumentException("The saved game file is damaged");
            }
            return Optional.ofNullable(snapshot);
        }

        @Override
        public boolean exists() {
            return damaged || snapshot != null;
        }

        @Override
        public void delete() {
            deletes++;
            snapshot = null;
            damaged = false;
        }
    }
}
