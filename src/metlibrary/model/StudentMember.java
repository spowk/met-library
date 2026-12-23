package metlibrary.model;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * A student member of the library. Students can only search the catalogue
 * and see their own account and borrowing history.
 */
public class StudentMember extends User {

    // name@domain.extension: no spaces, one @, and a dot followed by at least 2 letters at the end
    private static final Pattern EMAIL_FORMAT = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[A-Za-z]{2,}$");

    private String email;
    private BigDecimal finesOwed;   // unpaid fines

    /**
     * Creates a new student member. New members owe nothing.
     *
     * @param userId       unique ID
     * @param username     name used to log in
     * @param passwordHash hashed password
     * @param fullName     full name
     * @param email        e-mail address
     */
    public StudentMember(String userId, String username, String passwordHash, String fullName, String email) {
        super(userId, username, passwordHash, fullName);
        setEmail(email);
        this.finesOwed = BigDecimal.ZERO.setScale(2);
    }

    /**
     * Students cannot manage the library.
     *
     * @return always false
     */
    @Override
    public boolean canManageLibrary() {
        return false;
    }

    /**
     * Returns the role of the user.
     *
     * @return "Student"
     */
    @Override
    public String getRole() {
        return "Student";
    }

    /**
     * Returns the total of unpaid fines.
     *
     * @return the amount owed
     */
    public BigDecimal getFinesOwed() {
        return finesOwed;
    }

    /**
     * Adds a fine to the member's balance.
     *
     * @param amount the fine
     * @throws IllegalArgumentException if the amount is negative
     */
    public void addFine(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("A fine cannot be negative.");
        }
        finesOwed = finesOwed.add(amount).setScale(2);
    }

    /**
     * Records a payment of fines.
     *
     * @param amount the amount paid
     * @throws IllegalArgumentException if the amount is 0 or less, or more than the amount owed
     */
    public void payFine(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("The payment must be more than " + Money.format(BigDecimal.ZERO) + ".");
        }
        if (amount.compareTo(finesOwed) > 0) {
            throw new IllegalArgumentException("The payment (" + Money.format(amount)
                    + ") is more than the amount owed (" + Money.format(finesOwed) + ").");
        }
        finesOwed = finesOwed.subtract(amount).setScale(2);
    }

    /**
     * Returns the e-mail address.
     *
     * @return the e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Changes the e-mail address.
     *
     * @param email the new e-mail, e.g. name@example.com
     * @throws IllegalArgumentException if the e-mail is not in the form name@domain.extension
     */
    public final void setEmail(String email) {
        if (email == null || !EMAIL_FORMAT.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("'" + email + "' is not a valid e-mail address (example: name@example.com).");
        }
        this.email = email.trim();
    }
}