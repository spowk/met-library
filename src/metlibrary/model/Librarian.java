package metlibrary.model;

/**
 * A librarian. Librarians manage the catalogue, the members and the loans.
 */
public class Librarian extends User {

    /**
     * Creates a new librarian.
     *
     * @param userId       unique ID
     * @param username     name used to log in
     * @param passwordHash hashed password
     * @param fullName     full name
     */
    public Librarian(String userId, String username, String passwordHash, String fullName) {
        super(userId, username, passwordHash, fullName);
    }

    /**
     * Librarians can manage the library.
     *
     * @return always true
     */
    @Override
    public boolean canManageLibrary() {
        return true;
    }

    /**
     * Returns the role of the user.
     *
     * @return "Librarian"
     */
    @Override
    public String getRole() {
        return "Librarian";
    }
}