package com.eduludo;

import com.eduludo.Controller.AppController;
import com.eduludo.persistence.CsvHistoryRepository;
import com.eduludo.persistence.PendingHistoryRepository;
import com.eduludo.persistence.SaveFolder;
import com.eduludo.persistence.DataPaths;
import com.eduludo.persistence.EncryptedQuestionRepository;
import com.eduludo.persistence.SqliteQuestionRepository;
import com.eduludo.persistence.QuestionRepository;
import com.eduludo.security.AuthService;
import com.eduludo.security.CryptoBox;
import com.eduludo.service.QuestionService;
import com.eduludo.View.Dialogs;
import com.eduludo.View.Prompter;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Entry point. Wires the layers together (persistence, security, services, controllers, views) and opens the window.
 * Any unexpected error is written to {@code error.log} in the data folder and shown to the user instead of a silent crash.
 */
public final class App {

    /** Key material for the question-bank file encryption (see SECURITY.md for what this does and does not protect). */
    private static final char[] QUESTION_FILE_SECRET = "EduLudo/question-bank/AES-GCM/v1".toCharArray();

    private App() {
    }

    /** True while an error dialog is on screen, so a failure inside it cannot trigger another one. */
    private static final AtomicBoolean showingCrashDialog = new AtomicBoolean(false);

    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("EduLudo is a desktop game and needs a graphical display.");
            System.exit(1);
            return;
        }
        returnUnusedMemory();
        DataPaths paths = DataPaths.defaults();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> reportCrash(paths, error));
        SwingUtilities.invokeLater(() -> launch(paths));
    }

    /**
     * Java keeps memory it needed once. With these limits it gives most of it back to the computer, so the whole program
     * stays below the 512 MB of NFR-02. Without them the game works too.
     */
    static void returnUnusedMemory() {
        try {
            var machine = java.lang.management.ManagementFactory.getPlatformMXBean(
                    com.sun.management.HotSpotDiagnosticMXBean.class);
            machine.setVMOption("MinHeapFreeRatio", "10");
            machine.setVMOption("MaxHeapFreeRatio", "30");
        } catch (RuntimeException | LinkageError e) {
            // another kind of Java: it keeps its own limits
        }
    }

    private static void launch(DataPaths paths) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // the default look and feel is fine too
        }
        AuthService auth = new AuthService(paths.adminCredentials());
        QuestionService questions = openQuestionBank(paths, auth, Prompter.SWING);
        if (questions == null) {
            System.exit(1);
            return;
        }
        auth.bindTo(questions);
        CsvHistoryRepository.seedFromCourseTemplate(paths.history());
        PendingHistoryRepository history = new PendingHistoryRepository(new CsvHistoryRepository(paths.history()),
                paths.pendingHistory());
        try {
            history.writePending(); // SRS FR-9.4: results kept for later are written at the next start
        } catch (RuntimeException e) {
            // The results stay in history_pending.csv and are tried again when the next game is written.
        }
        new AppController(questions, auth, history, new SaveFolder(paths.saves(), paths.savedGame()))
                .useProfiles(new com.eduludo.service.ProfileService(
                        new com.eduludo.persistence.SqliteProfileRepository(paths.profiles())))
                .useLearning(new com.eduludo.service.LearningService(
                        new com.eduludo.persistence.SqliteAnswerRepository(paths.learning())))
                .show();
    }

    /**
     * Opens the question bank. If the file is damaged or was edited by hand, offers to restore the default questions.
     * Returns null if the player declines (the game then closes).
     */
    static QuestionService openQuestionBank(DataPaths paths, AuthService auth, Prompter prompts) {
        CryptoBox crypto = new CryptoBox(QUESTION_FILE_SECRET);
        try {
            return new QuestionService(questionRepository(paths, crypto), auth, new Random());
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            boolean restore = prompts.confirm(null, "Restore question bank?",
                    "The question bank is damaged or was changed outside the game:\n" + e.getMessage()
                            + "\n\nRestore the original questions? (The damaged file is kept as a backup.)");
            if (!restore) {
                return null;
            }
            try {
                String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
                for (Path damaged : new Path[] {paths.database(), paths.questions()}) {
                    if (Files.exists(damaged)) {
                        Files.move(damaged, damaged.resolveSibling(damaged.getFileName() + ".damaged-" + stamp));
                    }
                }
                return new QuestionService(questionRepository(paths, crypto), auth, new Random());
            } catch (IOException | RuntimeException ex) {
                prompts.error(null, "The question bank could not be restored: " + ex.getMessage());
                return null;
            }
        }
    }

    /** The SQLite question database; an Iteration 2 {@code questions.dat} is taken over on the first start. */
    static SqliteQuestionRepository questionRepository(DataPaths paths, CryptoBox crypto) {
        QuestionRepository legacy = Files.exists(paths.questions()) && !Files.exists(paths.database())
                ? new EncryptedQuestionRepository(paths.questions(), crypto) : null;
        return new SqliteQuestionRepository(paths.database(), crypto, EncryptedQuestionRepository::readDefaultResource,
                legacy);
    }

    /** Package-private for the regression test of the Iteration 1 defect "the crash reporter could loop forever". */
    static void reportCrash(DataPaths paths, Throwable error) {
        StringWriter sw = new StringWriter();
        error.printStackTrace(new PrintWriter(sw));
        Path logFile = paths.base().resolve("error.log");
        try {
            Files.createDirectories(paths.base());
            Files.writeString(logFile, LocalDateTime.now() + System.lineSeparator() + sw + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // nothing more we can do
        }
        System.err.println(sw);
        // Show at most one error dialog at a time. If showing it fails too (for example, no display),
        // do not report that failure again: that would loop forever and keep growing error.log.
        if (GraphicsEnvironment.isHeadless() || !showingCrashDialog.compareAndSet(false, true)) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try {
                Dialogs.error(null, "Unexpected error: " + error + "\nDetails were saved to " + logFile);
            } catch (Throwable dialogFailure) {
                System.err.println("Could not show the error dialog: " + dialogFailure);
            } finally {
                showingCrashDialog.set(false);
            }
        });
    }
}

