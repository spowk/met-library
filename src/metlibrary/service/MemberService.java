package metlibrary.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.model.User;
import metlibrary.security.PasswordHasher;

/**
 * Rules for managing student member accounts. Only librarians can use these methods.
 */
public class MemberService {

    /** Smallest number of characters allowed in a password. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    private final LibraryRepository repository;

    /**
     * Creates the service.
     *
     * @param repository the shared data store
     */
    public MemberService(LibraryRepository repository) {
        this.repository = repository;
    }

    /**
     * Adds a new student member.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param username name used to log in
     * @param password first password of the student
     * @param fullName full name
     * @param email    e-mail address
     * @return the new member
     */
    public StudentMember addMember(User actor, String username, char[] password, String fullName, String email) {
        requireLibrarian(actor);
        checkPasswordStrength(password);
        String hash = PasswordHasher.hash(password);
        synchronized (repository) {
            StudentMember member = new StudentMember(repository.nextMemberId(), username, hash, fullName, email);
            repository.addUser(member);
            return member;
        }
    }

    /**
     * Checks that a password follows the password rules: at least 8 characters,
     * with a capital letter, a small letter, a number and a symbol.
     *
     * @param password the password to check
     * @throws IllegalArgumentException with a message that lists what is missing
     */
    public static void checkPasswordStrength(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must have at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSymbol = false;
        for (char c : password) {
            if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else if (!Character.isWhitespace(c)) {
                hasSymbol = true;
            }
        }
        List<String> missing = new ArrayList<>();
        if (!hasUpper) {
            missing.add("a capital letter");
        }
        if (!hasLower) {
            missing.add("a small letter");
        }
        if (!hasDigit) {
            missing.add("a number");
        }
        if (!hasSymbol) {
            missing.add("a symbol (e.g. ! $ # @)");
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Password must also contain: " + String.join(", ", missing) + ".");
        }
    }

    /**
     * Changes the details of a student member. All values are checked first,
     * so nothing changes if one of them is wrong.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the member
     * @param username new username
     * @param fullName new full name
     * @param email    new e-mail
     */
    public void editMember(User actor, String memberId, String username, String fullName, String email) {
        requireLibrarian(actor);
        synchronized (repository) {
            StudentMember member = requireMember(memberId);
            User other = repository.findUserByUsername(username == null ? "" : username.trim());
            if (other != null && !other.getUserId().equals(memberId)) {
                throw new IllegalArgumentException("Username " + username + " is already used.");
            }
            // Check all values on a temporary object first, so a wrong value changes nothing
            new StudentMember(memberId, username, member.getPasswordHash(), fullName, email);

            member.setUsername(username);
            member.setFullName(fullName);
            member.setEmail(email);
        }
    }

    /**
     * Records that a member paid some or all of their fines.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the member
     * @param amount   the amount paid
     */
    public void recordPayment(User actor, String memberId, BigDecimal amount) {
        requireLibrarian(actor);
        synchronized (repository) {
            requireMember(memberId).payFine(amount);
        }
    }

    /**
     * Bans a student member, so they cannot log in.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the member
     * @param reason   why the member is banned
     */
    public void banMember(User actor, String memberId, String reason) {
        requireLibrarian(actor);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Please give a reason for the ban.");
        }
        synchronized (repository) {
            StudentMember member = requireMember(memberId);
            if (member.isBlocked()) {
                throw new IllegalStateException("This member is already blocked (" + member.getBlockReason() + ").");
            }
            member.block("Banned by librarian: " + reason.trim());
        }
    }

    /**
     * Removes the ban or the automatic lock of a student member.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the member
     */
    public void unbanMember(User actor, String memberId) {
        requireLibrarian(actor);
        synchronized (repository) {
            StudentMember member = requireMember(memberId);
            if (!member.isBlocked()) {
                throw new IllegalStateException("This member is not blocked.");
            }
            member.unblock();
        }
    }

    /**
     * Deletes a student member. A member who still has items on loan cannot be deleted.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the member
     */
    public void deleteMember(User actor, String memberId) {
        requireLibrarian(actor);
        synchronized (repository) {
            requireMember(memberId);
            for (Loan loan : repository.getAllLoans()) {
                if (loan.isActive() && loan.getMemberId().equals(memberId)) {
                    throw new IllegalStateException("This member still has items on loan.");
                }
            }
            repository.removeUser(memberId);
        }
    }

    /**
     * Returns all student members.
     *
     * @param actor the logged-in user (must be a librarian)
     * @return the members
     */
    public List<StudentMember> getAllMembers(User actor) {
        requireLibrarian(actor);
        return repository.getAllMembers();
    }

    private StudentMember requireMember(String memberId) {
        if (repository.findUser(memberId) instanceof StudentMember member) {
            return member;
        }
        throw new IllegalArgumentException("No student member with ID " + memberId + ".");
    }

    private void requireLibrarian(User actor) {
        if (actor == null || !actor.canManageLibrary()) {
            throw new SecurityException("Only librarians can manage members.");
        }
    }
}