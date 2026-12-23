package metlibrary.model;

/**
 * Abstract parent class for everyone who can log in to the system.
 * Librarian and StudentMember extend this class.
 */
public abstract class User {

    private final String userId;    // unique ID, never changes
    private String username;
    private String passwordHash;    // we never store the real password
    private String fullName;
    private boolean blocked;        // true = the user cannot log in
    private String blockReason;     // why the user was blocked ("" if not blocked)

    /**
     * Creates a new user. New users are not blocked.
     *
     * @param userId       unique ID of the user
     * @param username     name used to log in
     * @param passwordHash hashed password
     * @param fullName     full name of the user
     */
    protected User(String userId, String username, String passwordHash, String fullName) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be empty.");
        }
        this.userId = userId;
        setUsername(username);
        setPasswordHash(passwordHash);
        setFullName(fullName);
        this.blocked = false;
        this.blockReason = "";
    }

    /**
     * Says if this user is allowed to manage the library
     * (catalogue, members and loans).
     *
     * @return true for a librarian, false for a student
     */
    public abstract boolean canManageLibrary();

    /**
     * Returns the role of the user, e.g. "Librarian" or "Student".
     *
     * @return the role
     */
    public abstract String getRole();

    /**
     * Blocks the user, so they cannot log in.
     *
     * @param reason why the user is blocked
     * @throws IllegalArgumentException if no reason is given
     */
    public void block(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required to block a user.");
        }
        this.blocked = true;
        this.blockReason = reason.trim();
    }

    /**
     * Removes the block, so the user can log in again.
     */
    public void unblock() {
        this.blocked = false;
        this.blockReason = "";
    }

    /**
     * Checks if the user is blocked.
     *
     * @return true if the user cannot log in
     */
    public boolean isBlocked() {
        return blocked;
    }

    /**
     * Returns why the user was blocked.
     *
     * @return the reason, or an empty text if not blocked
     */
    public String getBlockReason() {
        return blockReason;
    }

    /**
     * Returns the unique ID of the user.
     *
     * @return the user ID
     */
    public String getUserId() {
        return userId;
    }

    /**
     * Returns the username.
     *
     * @return the username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Changes the username.
     *
     * @param username the new username
     * @throws IllegalArgumentException if the username is empty
     */
    public final void setUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        this.username = username.trim();
    }

    /**
     * Returns the hashed password.
     *
     * @return the password hash
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * Changes the hashed password.
     *
     * @param passwordHash the new password hash
     * @throws IllegalArgumentException if the hash is empty
     */
    public final void setPasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash cannot be empty.");
        }
        this.passwordHash = passwordHash;
    }

    /**
     * Returns the full name.
     *
     * @return the full name
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Changes the full name.
     *
     * @param fullName the new full name
     * @throws IllegalArgumentException if the name is empty
     */
    public final void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }
}