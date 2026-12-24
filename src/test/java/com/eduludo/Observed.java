package com.eduludo;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.function.Executable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/**
 * The same checks as JUnit's {@code assertEquals} and {@code assertThrows}, but each one also writes the value the
 * code really returned to {@code build/observed-values.tsv} (test class, test method, value). The tests document
 * (docs/iteration3/make_tests_doc.py) shows these values in its "Actual value" column, so the column holds what the
 * last build observed and not a copy of the expected value.
 */
public final class Observed {

    /** Where the values are written; {@code build.bat} deletes the build folder first, so each build starts empty. */
    public static final Path FILE = Path.of("build", "observed-values.tsv");

    /** The first value of a test run starts a new file, so values of an earlier run (e.g. from an IDE) never mix in. */
    private static boolean started;

    private Observed() {
    }

    public static void assertEquals(Object expected, Object actual) {
        record(actual);
        Assertions.assertEquals(expected, actual);
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        record(actual);
        Assertions.assertEquals(expected, actual, message);
    }

    public static void assertEquals(long expected, long actual) {
        record(actual);
        Assertions.assertEquals(expected, actual);
    }

    public static void assertEquals(long expected, long actual, String message) {
        record(actual);
        Assertions.assertEquals(expected, actual, message);
    }

    public static void assertEquals(double expected, double actual) {
        record(actual);
        Assertions.assertEquals(expected, actual);
    }

    public static void assertEquals(double expected, double actual, String message) {
        record(actual);
        Assertions.assertEquals(expected, actual, message);
    }

    public static void assertEquals(double expected, double actual, double delta) {
        record(actual);
        Assertions.assertEquals(expected, actual, delta);
    }

    public static void assertEquals(double expected, double actual, double delta, String message) {
        record(actual);
        Assertions.assertEquals(expected, actual, delta, message);
    }

    public static <T extends Throwable> T assertThrows(Class<T> expected, Executable executable) {
        T thrown = Assertions.assertThrows(expected, executable);
        record(thrown.getClass().getSimpleName() + ": " + thrown.getMessage());
        return thrown;
    }

    public static <T extends Throwable> T assertThrows(Class<T> expected, Executable executable, String message) {
        T thrown = Assertions.assertThrows(expected, executable, message);
        record(thrown.getClass().getSimpleName() + ": " + thrown.getMessage());
        return thrown;
    }

    /** Writes one observed value for the test method that is running. */
    public static synchronized void record(Object value) {
        Optional<StackWalker.StackFrame> test = StackWalker.getInstance().walk(frames -> frames
                .filter(f -> f.getClassName().startsWith("com.eduludo.") && f.getClassName().endsWith("Test"))
                .reduce((first, second) -> second));
        if (test.isEmpty()) {
            return;
        }
        // the outermost frame of the test class is the test method itself (not a helper or a lambda)
        String method = test.get().getMethodName();
        if (method.startsWith("lambda$")) {
            method = method.substring(7, method.lastIndexOf('$'));
        }
        String cls = test.get().getClassName();
        cls = cls.substring(cls.lastIndexOf('.') + 1);
        if (value instanceof java.util.Collection<?> c && c.size() > 3) {
            value = "a list of " + c.size() + " items";      // a long list is shown by its size
        } else if (value instanceof java.util.Map<?, ?> m && m.size() > 3) {
            value = "a map of " + m.size() + " entries";
        }
        String text = String.valueOf(value).replace("\t", " ").replace("\r", "").replace("\n", " ⏎ ");
        try {
            Files.createDirectories(FILE.getParent());
            if (!started) {
                Files.deleteIfExists(FILE);
                started = true;
            }
            Files.writeString(FILE, cls + "\t" + method + "\t" + text + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
