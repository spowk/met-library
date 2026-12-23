package metlibrary.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import metlibrary.model.User;
import metlibrary.security.PasswordHasher;

/**
 * Checks usernames and passwords when someone logs in, and protects accounts
 * against password guessing (brute force).
 *
 * After 5 wrong passwords within 10 minutes:
 * a student account is blocked until a librarian unblocks it;
 * a librarian account is locked for 10 minutes (so the library can never lose all its librarians).
 */
public class AuthService {

    /** Number of wrong passwords that locks an account. */
    public static final int MAX_FAILED_ATTEMPTS = 5;

    /** Time window for counting wrong passwords, and how long a librarian is locked. */
    public static final Duration WINDOW = Duration.ofMinutes(10);

    /** Reason saved when a student is blocked automatically. */
    public static final String AUTO_BLOCK_REASON = "Locked after " + MAX_FAILED_ATTEMPTS
            + " wrong passwords within " + WINDOW.toMinutes() + " minutes";

    private static final String INVALID_LOGIN = "Invalid username or password.";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final LibraryRepository repository;

    // Times of recent wrong passwords per user ID (kept only in memory)
    private final Map<String, Deque<Instant>> failedAttempts = new HashMap<>();
    // Librarians who are locked for a short time, and until when
    private final Map<String, Instant> librarianLockedUntil = new HashMap<>();

    /**
     * Creates the service.
     *
     * @param repository the shared data store
     */
    public AuthService(LibraryRepository repository) {
        this.repository = repository;
    }

    /**
     * Logs a user in.
     *
     * @param username the username typed by the user
     * @param password the password typed by the user
     * @return the logged-in user
     * @throws SecurityException if the login is refused (the message says why)
     */
    public User login(String username, char[] password) {
        try {
            User user = repository.findUserByUsername(username == null ? "" : username.trim());
            if (user == null) {
                throw new SecurityException(INVALID_LOGIN);
            }

            // A librarian who is locked for a short time cannot even try
            Instant lockedUntil = getLibrarianLock(user);
            if (lockedUntil != null) {
                LocalTime time = LocalTime.ofInstant(lockedUntil, ZoneId.systemDefault());
                throw new SecurityException("Too many wrong passwords. Please try again after "
                        + TIME.format(time) + ".");
            }

            if (!PasswordHasher.verify(password, user.getPasswordHash())) {
                recordFailedAttempt(user);
                // Same message for every wrong password, so nobody can find out
                // which usernames exist or which accounts are blocked
                throw new SecurityException(INVALID_LOGIN);
            }

            // Only someone who knows the right password learns that the account is blocked
            if (user.isBlocked()) {
                throw new SecurityException("Your account is blocked (" + user.getBlockReason()
                        + "). Please contact a librarian.");
            }

            clearFailedAttempts(user);
            return user;
        } finally {
            PasswordHasher.wipe(password);
        }
    }

    // Returns the end of a librarian's short lock, or null if not locked
    private synchronized Instant getLibrarianLock(User user) {
        Instant until = librarianLockedUntil.get(user.getUserId());
        if (until == null) {
            return null;
        }
        if (Instant.now().isAfter(until)) {
            librarianLockedUntil.remove(user.getUserId());   // the lock has ended
            return null;
        }
        return until;
    }

    // Remembers a wrong password and locks the account after too many in the time window
    private synchronized void recordFailedAttempt(User user) {
        Instant now = Instant.now();
        Deque<Instant> attempts = failedAttempts.computeIfAbsent(user.getUserId(), id -> new ArrayDeque<>());
        attempts.addLast(now);

        // Forget attempts that are older than the time window
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(now.minus(WINDOW))) {
            attempts.removeFirst();
        }

        if (attempts.size() >= MAX_FAILED_ATTEMPTS) {
            attempts.clear();
            if (user.canManageLibrary()) {
                librarianLockedUntil.put(user.getUserId(), now.plus(WINDOW));
            } else {
                synchronized (repository) {
                    // An existing block keeps its first reason; nothing changes
                    if (!user.isBlocked()) {
                        user.block(AUTO_BLOCK_REASON);
                    }
                }
            }
        }
    }

    private synchronized void clearFailedAttempts(User user) {
        failedAttempts.remove(user.getUserId());
    }
}