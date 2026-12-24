package com.eduludo.security;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The admin password is tied to the question bank it protects, and the login lockout is kept on disk.
 * (Review findings: deleting the password file must not hand out admin access; a restart must not reset the
 * lockout.)
 */
class AdminBindingTest {

    private static final char[] PASSWORD = "secret123".toCharArray();

    /** Stands in for the question bank. */
    private static final class Bank implements BankOwner {
        String owner;

        @Override
        public String owner() {
            return owner;
        }

        @Override
        public void setOwner(String ownerId) {
            owner = ownerId;
        }
    }

    private static final class FixedClock extends Clock {
        Instant now = Instant.parse("2026-12-06T12:00:00Z");

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final FixedClock clock = new FixedClock();
    private final Bank bank = new Bank();

    private AuthService auth(Path file) {
        AuthService auth = new AuthService(file, clock, 1000);
        auth.bindTo(bank);
        return auth;
    }

    private static Path file() throws Exception {
        return Files.createTempDirectory("eduludo-bind").resolve("admin.properties");
    }

    @Test
    void creatingThePasswordMakesTheAdminTheOwnerOfTheBank() throws Exception {
        AuthService auth = auth(file());
        auth.createAdmin(PASSWORD);
        assertNotNull(bank.owner);
        assertTrue(auth.isValid(auth.login(PASSWORD)));
    }

    @Test
    void aDeletedPasswordFileCannotBeRecreatedWhileTheBankBelongsToAnAdmin() throws Exception {
        Path file = file();
        auth(file).createAdmin(PASSWORD);
        Files.delete(file);

        AuthService restarted = auth(file);
        assertTrue(restarted.isPasswordFileMissing());
        assertFalse(restarted.isConfigured());
        assertThrows(SecurityException.class, () -> restarted.createAdmin("another123".toCharArray()));
    }

    @Test
    void aPasswordFileFromAnotherBankIsRefused() throws Exception {
        Path file = file();
        auth(file).createAdmin(PASSWORD);
        bank.owner = "someone-else";
        SecurityException e = assertThrows(SecurityException.class, () -> auth(file).login(PASSWORD));
        assertTrue(e.getMessage().contains("does not belong"), e.getMessage());
    }

    @Test
    void anOlderSetupIsLinkedToTheBankAtTheFirstLogin() throws Exception {
        Path file = file();
        new AuthService(file, clock, 1000).createAdmin(PASSWORD); // made before banks had an owner
        assertEquals(null, bank.owner);
        AuthService upgraded = auth(file);
        assertTrue(upgraded.isValid(upgraded.login(PASSWORD)));
        assertNotNull(bank.owner, "linked at the first login");
        AuthService later = auth(file);
        assertTrue(later.isValid(later.login(PASSWORD)), "and keeps working");
    }

    @Test
    void theLockoutSurvivesARestart() throws Exception {
        Path file = file();
        AuthService first = auth(file);
        first.createAdmin(PASSWORD);
        for (int i = 0; i < 4; i++) {
            assertThrows(SecurityException.class, () -> first.login("wrong999".toCharArray()));
        }
        // Restarting the game does not give five new attempts: the fifth wrong one still locks.
        AuthService second = auth(file);
        SecurityException locked = assertThrows(SecurityException.class, () -> second.login("wrong999".toCharArray()));
        assertTrue(locked.getMessage().contains("locked"), locked.getMessage());

        AuthService third = auth(file);
        SecurityException stillLocked = assertThrows(SecurityException.class, () -> third.login(PASSWORD));
        assertTrue(stillLocked.getMessage().startsWith("Too many wrong attempts"), "even the right password waits");

        clock.now = clock.now.plus(AuthService.LOCKOUT).plusSeconds(1);
        AuthService fourth = auth(file);
        assertTrue(fourth.isValid(fourth.login(PASSWORD)), "works again after the lockout");
    }
}
