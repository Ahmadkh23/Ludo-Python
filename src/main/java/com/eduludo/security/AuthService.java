package com.eduludo.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Protects the question management wizard (admin only).
 *
 * <ul>
 *   <li>The admin password is stored only as a salted PBKDF2 hash ({@link PasswordHasher}).</li>
 *   <li>On the first visit, the admin creates the password (8 to 64 characters, SRS FR-10.2).</li>
 *   <li>Five wrong passwords lock the login for 60 seconds (brute-force protection).</li>
 *   <li>A successful login returns an {@link AdminSession} that expires after 15 minutes. The question
 *       service checks it on every protected operation, so the protection is in the logic layer and not
 *       only in the UI.</li>
 * </ul>
 */
public final class AuthService {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCKOUT = Duration.ofSeconds(60);
    /** SRS FR-10.3: an admin session ends after 5 minutes without any admin action. */
    public static final Duration IDLE_TIMEOUT = Duration.ofMinutes(5);
    /** A session never lasts longer than this, even while it is in use. */
    public static final Duration SESSION_TTL = Duration.ofMinutes(15);
    public static final int MIN_PASSWORD_LENGTH = 8;
    /** SRS FR-10.2: at most 64 characters. */
    public static final int MAX_PASSWORD_LENGTH = 64;
    private final Map<String, Instant> lastUse = new HashMap<>();

    private final Path credentialsFile;
    private final Clock clock;
    private final int iterations;
    private final Map<String, Instant> sessions = new HashMap<>();
    private final SecureRandom random = new SecureRandom();
    private BankOwner bank;

    public AuthService(Path credentialsFile) {
        this(credentialsFile, Clock.systemUTC(), PasswordHasher.DEFAULT_ITERATIONS);
    }

    /** For tests: custom clock and a lower iteration count. */
    public AuthService(Path credentialsFile, Clock clock, int iterations) {
        this.credentialsFile = credentialsFile;
        this.clock = clock;
        this.iterations = iterations;
    }

    /** Links the password to the data it protects (see {@link BankOwner}). */
    public synchronized void bindTo(BankOwner bank) {
        this.bank = bank;
    }

    /** True once an admin password exists. */
    public boolean isConfigured() {
        return Files.exists(credentialsFile);
    }

    /**
     * True when the password file is gone but the question bank still belongs to an admin: a new password may only
     * be set after the bank is reset to the original questions.
     */
    public synchronized boolean isPasswordFileMissing() {
        return !isConfigured() && bank != null && bank.owner() != null;
    }

    /** Returns null if the password is acceptable, otherwise the reason. */
    public static String validateNewPassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            return "The password must have at least " + MIN_PASSWORD_LENGTH + " characters.";
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return "The password can have at most " + MAX_PASSWORD_LENGTH + " characters.";
        }
        return null; // SRS FR-10.2: 8-64 characters; nothing else is required
    }

    /** First-time setup. Only allowed while no admin password exists. */
    public synchronized void createAdmin(char[] password) {
        if (isConfigured()) {
            throw new SecurityException("An admin password already exists");
        }
        if (isPasswordFileMissing()) {
            throw new SecurityException("The admin password file is missing, but the question bank belongs to an "
                    + "admin. A new password can only be set after the questions are reset to the original ones.");
        }
        String problem = validateNewPassword(password);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        String id = newId();
        Properties p = new Properties();
        p.setProperty("id", id);
        setPassword(p, password);
        save(p);
        if (bank != null) {
            bank.setOwner(id);
        }
    }

    /**
     * Checks the password.
     *
     * @throws SecurityException with a user-readable message if it is wrong or the login is locked
     */
    public synchronized AdminSession login(char[] password) {
        Instant now = clock.instant();
        if (!isConfigured()) {
            throw new SecurityException("No admin password has been set yet");
        }
        Properties p = load();
        // The lockout is kept in the file, so restarting the game does not give five new attempts.
        Instant lockedUntil = Instant.ofEpochMilli(Long.parseLong(p.getProperty("lockedUntil", "0")));
        if (now.isBefore(lockedUntil)) {
            long secs = Duration.between(now, lockedUntil).toSeconds() + 1;
            throw new SecurityException("Too many wrong attempts. Try again in " + secs + " seconds.");
        }
        int failedAttempts = Integer.parseInt(p.getProperty("failedAttempts", "0"));
        byte[] salt = Base64.getDecoder().decode(p.getProperty("salt"));
        byte[] hash = Base64.getDecoder().decode(p.getProperty("hash"));
        int iters = Integer.parseInt(p.getProperty("iterations"));
        if (!PasswordHasher.verify(password, salt, iters, hash)) {
            failedAttempts++;
            if (failedAttempts >= MAX_ATTEMPTS) {
                p.setProperty("failedAttempts", "0");
                p.setProperty("lockedUntil", Long.toString(now.plus(LOCKOUT).toEpochMilli()));
                save(p);
                throw new SecurityException("Wrong password. Login is locked for " + LOCKOUT.toSeconds() + " seconds.");
            }
            p.setProperty("failedAttempts", Integer.toString(failedAttempts));
            save(p);
            throw new SecurityException("Wrong password (" + (MAX_ATTEMPTS - failedAttempts) + " attempts left).");
        }
        requireSameOwner(p);
        if (failedAttempts != 0 || p.getProperty("lockedUntil") != null) {
            p.remove("failedAttempts");
            p.remove("lockedUntil");
            save(p);
        }
        byte[] tokenBytes = new byte[24];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expires = now.plus(SESSION_TTL);
        sessions.put(token, expires);
        lastUse.put(token, now);
        return new AdminSession(token, expires);
    }

    public synchronized boolean isValid(AdminSession session) {
        if (session == null) {
            return false;
        }
        Instant expires = sessions.get(session.token());
        if (expires == null) {
            return false;
        }
        Instant now = clock.instant();
        Instant used = lastUse.getOrDefault(session.token(), now);
        if (!now.isBefore(expires) || !now.isBefore(used.plus(IDLE_TIMEOUT))) {
            sessions.remove(session.token());
            lastUse.remove(session.token());
            return false;
        }
        lastUse.put(session.token(), now); // every admin action keeps the session alive
        return true;
    }

    /**
     * True if the session has ended (logged out, idle for {@link #IDLE_TIMEOUT}, or past its hard limit).
     * Unlike {@link #isValid} this check does not count as activity, so a screen timer can call it.
     */
    public synchronized boolean hasExpired(AdminSession session) {
        if (session == null || !sessions.containsKey(session.token())) {
            return true;
        }
        Instant now = clock.instant();
        Instant used = lastUse.getOrDefault(session.token(), now);
        return !now.isBefore(sessions.get(session.token())) || !now.isBefore(used.plus(IDLE_TIMEOUT));
    }

    /** @throws SecurityException if the session is missing, expired or logged out */
    public void requireValid(AdminSession session) {
        if (!isValid(session)) {
            throw new SecurityException("Admin login required (the session is missing or expired)");
        }
    }

    public synchronized void logout(AdminSession session) {
        if (session != null) {
            sessions.remove(session.token());
            lastUse.remove(session.token());
        }
    }

    /** Changes the admin password. Needs a valid session and the current password. */
    public synchronized void changePassword(AdminSession session, char[] currentPassword, char[] newPassword) {
        requireValid(session);
        Properties p = load();
        Instant lockedUntil = Instant.ofEpochMilli(Long.parseLong(p.getProperty("lockedUntil", "0")));
        if (clock.instant().isBefore(lockedUntil)) {
            logout(session);
            throw new SecurityException("Too many wrong attempts. Try again in "
                    + (Duration.between(clock.instant(), lockedUntil).toSeconds() + 1) + " seconds.");
        }
        byte[] salt = Base64.getDecoder().decode(p.getProperty("salt"));
        byte[] hash = Base64.getDecoder().decode(p.getProperty("hash"));
        int iters = Integer.parseInt(p.getProperty("iterations"));
        if (!PasswordHasher.verify(currentPassword, salt, iters, hash)) {
            // A wrong current password counts toward the same lockout as a wrong login (SRS FR-10.1).
            int failedAttempts = Integer.parseInt(p.getProperty("failedAttempts", "0")) + 1;
            if (failedAttempts >= MAX_ATTEMPTS) {
                p.setProperty("failedAttempts", "0");
                p.setProperty("lockedUntil", Long.toString(clock.instant().plus(LOCKOUT).toEpochMilli()));
                save(p);
                logout(session);
                throw new SecurityException("The current password is wrong. You were logged out and login is locked for "
                        + LOCKOUT.toSeconds() + " seconds.");
            }
            p.setProperty("failedAttempts", Integer.toString(failedAttempts));
            save(p);
            throw new SecurityException("The current password is wrong (" + (MAX_ATTEMPTS - failedAttempts) + " attempts left).");
        }
        String problem = validateNewPassword(newPassword);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        setPassword(p, newPassword);
        p.remove("failedAttempts");
        p.remove("lockedUntil");
        save(p);
    }

    /**
     * The password file must belong to this question bank. A bank without an owner (made before owners were
     * recorded) is linked to the admin at the first login.
     */
    private void requireSameOwner(Properties p) {
        if (bank == null) {
            return;
        }
        String owner = bank.owner();
        String id = p.getProperty("id");
        if (owner == null) {
            if (id == null) {
                id = newId();
                p.setProperty("id", id);
                save(p);
            }
            bank.setOwner(id);
        } else if (!owner.equals(id)) {
            throw new SecurityException("This admin password file does not belong to this question bank");
        }
    }

    private String newId() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void setPassword(Properties p, char[] password) {
        byte[] salt = PasswordHasher.newSalt();
        byte[] hash = PasswordHasher.hash(password, salt, iterations);
        p.setProperty("algorithm", "PBKDF2WithHmacSHA256");
        p.setProperty("iterations", Integer.toString(iterations));
        p.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        p.setProperty("hash", Base64.getEncoder().encodeToString(hash));
        Arrays.fill(hash, (byte) 0);
    }

    private void save(Properties p) {
        try {
            Files.createDirectories(credentialsFile.toAbsolutePath().getParent());
            Path tmp = credentialsFile.resolveSibling(credentialsFile.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                p.store(out, "EduLudo admin credentials - salted PBKDF2 hash, never the plain password");
            }
            Files.move(tmp, credentialsFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save admin credentials", e);
        }
    }

    private Properties load() {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(credentialsFile)) {
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read admin credentials", e);
        }
        if (p.getProperty("salt") == null || p.getProperty("hash") == null || p.getProperty("iterations") == null) {
            throw new SecurityException("The admin credentials file is damaged");
        }
        return p;
    }
}

