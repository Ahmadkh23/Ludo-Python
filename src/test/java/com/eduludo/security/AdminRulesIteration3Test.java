package com.eduludo.security;

import com.eduludo.Model.Question;
import com.eduludo.Model.QuestionLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Admin rules added in Iteration 3 (SRS FR-10.2, FR-10.3, FR-10.4). */
class AdminRulesIteration3Test {

    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-01T10:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private static char[] password(int length) {
        char[] p = new char[length];
        for (int i = 0; i < length; i++) {
            p[i] = i % 2 == 0 ? 'a' : '1';
        }
        return p;
    }

    @Test
    @DisplayName("FR-10.2 passwords of 8 and 64 characters are accepted, 7 and 65 are refused")
    void passwordLengthBoundaries() {
        assertTrue(AuthService.validateNewPassword(password(7)).contains("at least 8"));
        assertNull(AuthService.validateNewPassword(password(8)));
        assertNull(AuthService.validateNewPassword(password(64)));
        assertTrue(AuthService.validateNewPassword(password(65)).contains("at most 64"));
    }

    @Test
    @DisplayName("FR-10.3 a session ends after 5 minutes without activity, and activity keeps it open")
    void idleSessionsEndAfterFiveMinutes() throws Exception {
        TestClock clock = new TestClock();
        AuthService auth = new AuthService(Files.createTempDirectory("auth").resolve("admin.properties"), clock, 1000);
        auth.createAdmin("secret123".toCharArray());
        AdminSession s = auth.login("secret123".toCharArray());

        clock.now = clock.now.plus(Duration.ofMinutes(4));
        assertTrue(auth.isValid(s), "4 minutes idle: still open (and this use counts as activity)");
        clock.now = clock.now.plus(Duration.ofMinutes(4));
        assertTrue(auth.isValid(s), "4 more minutes after the last action: still open");
        clock.now = clock.now.plus(AuthService.IDLE_TIMEOUT);
        assertFalse(auth.isValid(s), "5 minutes without activity: closed");
        assertThrows(SecurityException.class, () -> auth.requireValid(s));
    }

    @Test
    @DisplayName("FR-10.3 even an active session ends 15 minutes after the login")
    void anActiveSessionStillEndsAfter15Minutes() throws Exception {
        TestClock clock = new TestClock();
        AuthService auth = new AuthService(Files.createTempDirectory("auth").resolve("admin.properties"), clock, 1000);
        auth.createAdmin("secret123".toCharArray());
        AdminSession s = auth.login("secret123".toCharArray());
        for (int minute = 0; minute < 14; minute++) {
            clock.now = clock.now.plus(Duration.ofMinutes(1));
            assertTrue(auth.isValid(s), "active at minute " + (minute + 1));
        }
        clock.now = clock.now.plus(Duration.ofMinutes(1));
        assertFalse(auth.isValid(s), "15 minutes after the login");
    }

    @Test
    @DisplayName("FR-10.4 question text up to 1,000 characters and answers up to 300 characters")
    void questionLengthLimits() {
        String a300 = "a".repeat(300);
        assertDoesNotThrow(() -> new Question(1, QuestionLevel.EASY, "t", "q".repeat(1000),
                List.of(a300, "b", "c", "d"), 0));
        IllegalArgumentException text = assertThrows(IllegalArgumentException.class, () -> new Question(1,
                QuestionLevel.EASY, "t", "q".repeat(1001), List.of("a", "b", "c", "d"), 0));
        assertTrue(text.getMessage().contains("1000"));
        IllegalArgumentException answer = assertThrows(IllegalArgumentException.class, () -> new Question(1,
                QuestionLevel.EASY, "t", "q", List.of(a300 + "a", "b", "c", "d"), 0));
        assertTrue(answer.getMessage().contains("300"));
        assertEquals(Question.MAX_TEXT_LENGTH, 1000);
    }
}
