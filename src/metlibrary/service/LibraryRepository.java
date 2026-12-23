package metlibrary.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.model.User;

/**
 * Central store for all items, users and loans while the program runs.
 * It is a Singleton: there is only one repository, shared by the whole program.
 * All methods are synchronized so that only one thread can change the data at a time.
 */
public final class LibraryRepository {

    private static final LibraryRepository INSTANCE = new LibraryRepository();

    // LinkedHashMap keeps the order in which records were added; the key is the ID
    private final Map<String, LibraryItem> items = new LinkedHashMap<>();
    private final Map<String, User> users = new LinkedHashMap<>();
    private final Map<String, Loan> loans = new LinkedHashMap<>();

    private int nextItemNumber = 1;
    private int nextMemberNumber = 1;
    private int nextLoanNumber = 1;

    // private constructor: nobody outside this class can create another repository
    private LibraryRepository() {
    }

    /**
     * Returns the single repository of the program.
     *
     * @return the repository
     */
    public static LibraryRepository getInstance() {
        return INSTANCE;
    }

    // ---------------------------------------------------------------- items

    /**
     * Adds an item to the catalogue.
     *
     * @param item the item to add
     * @throws IllegalArgumentException if an item with the same ID exists
     */
    public synchronized void addItem(LibraryItem item) {
        if (items.containsKey(item.getItemId())) {
            throw new IllegalArgumentException("Item " + item.getItemId() + " already exists.");
        }
        items.put(item.getItemId(), item);
    }

    /**
     * Finds an item by its ID.
     *
     * @param itemId the item ID
     * @return the item, or null if it does not exist
     */
    public synchronized LibraryItem findItem(String itemId) {
        return items.get(itemId);
    }

    /**
     * Removes an item from the catalogue.
     *
     * @param itemId the item ID
     */
    public synchronized void removeItem(String itemId) {
        items.remove(itemId);
    }

    /**
     * Returns a copy of the list of all items.
     *
     * @return all items
     */
    public synchronized List<LibraryItem> getAllItems() {
        return new ArrayList<>(items.values());
    }

    /**
     * Creates the next free item ID, e.g. B000001 or J000002.
     *
     * @param prefix "B" for a book or "J" for a journal
     * @return a new unique ID
     */
    public synchronized String nextItemId(String prefix) {
        String id;
        do {
            id = prefix + String.format("%06d", nextItemNumber++);
        } while (items.containsKey(id));
        return id;
    }

    // ---------------------------------------------------------------- users

    /**
     * Adds a user.
     *
     * @param user the user to add
     * @throws IllegalArgumentException if the ID or the username is already used
     */
    public synchronized void addUser(User user) {
        if (users.containsKey(user.getUserId())) {
            throw new IllegalArgumentException("User " + user.getUserId() + " already exists.");
        }
        if (findUserByUsername(user.getUsername()) != null) {
            throw new IllegalArgumentException("Username " + user.getUsername() + " is already used.");
        }
        users.put(user.getUserId(), user);
    }

    /**
     * Finds a user by ID.
     *
     * @param userId the user ID
     * @return the user, or null if not found
     */
    public synchronized User findUser(String userId) {
        return users.get(userId);
    }

    /**
     * Finds a user by username (used when logging in).
     *
     * @param username the username
     * @return the user, or null if not found
     */
    public synchronized User findUserByUsername(String username) {
        for (User user : users.values()) {
            if (user.getUsername().equalsIgnoreCase(username)) {
                return user;
            }
        }
        return null;
    }

    /**
     * Removes a user.
     *
     * @param userId the user ID
     */
    public synchronized void removeUser(String userId) {
        users.remove(userId);
    }

    /**
     * Returns a copy of the list of all users.
     *
     * @return all users
     */
    public synchronized List<User> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    /**
     * Returns a copy of the list of all student members.
     *
     * @return all students
     */
    public synchronized List<StudentMember> getAllMembers() {
        List<StudentMember> members = new ArrayList<>();
        for (User user : users.values()) {
            if (user instanceof StudentMember member) {
                members.add(member);
            }
        }
        return members;
    }

    /**
     * Creates the next free member ID, e.g. M00001.
     *
     * @return a new unique member ID
     */
    public synchronized String nextMemberId() {
        String id;
        do {
            id = "M" + String.format("%05d", nextMemberNumber++);
        } while (users.containsKey(id));
        return id;
    }

    // ---------------------------------------------------------------- loans

    /**
     * Adds a loan.
     *
     * @param loan the loan to add
     */
    public synchronized void addLoan(Loan loan) {
        loans.put(loan.getLoanId(), loan);
    }

    /**
     * Finds a loan by its ID.
     *
     * @param loanId the loan ID
     * @return the loan, or null if not found
     */
    public synchronized Loan findLoan(String loanId) {
        return loans.get(loanId);
    }

    /**
     * Removes a loan record.
     *
     * @param loanId the loan ID
     */
    public synchronized void removeLoan(String loanId) {
        loans.remove(loanId);
    }

    /**
     * Finds the active (not returned) loan of an item.
     *
     * @param itemId the item ID
     * @return the active loan, or null if the item is not on loan
     */
    public synchronized Loan findActiveLoanForItem(String itemId) {
        for (Loan loan : loans.values()) {
            if (loan.isActive() && loan.getItemId().equals(itemId)) {
                return loan;
            }
        }
        return null;
    }

    /**
     * Returns a copy of the list of all loans (active and returned).
     *
     * @return all loans
     */
    public synchronized List<Loan> getAllLoans() {
        return new ArrayList<>(loans.values());
    }

    /**
     * Creates the next free loan ID, e.g. LN000001.
     *
     * @return a new unique loan ID
     */
    public synchronized String nextLoanId() {
        String id;
        do {
            id = "LN" + String.format("%06d", nextLoanNumber++);
        } while (loans.containsKey(id));
        return id;
    }

    /**
     * Deletes all data. Used before loading the data files.
     */
    public synchronized void clear() {
        items.clear();
        users.clear();
        loans.clear();
        nextItemNumber = 1;
        nextMemberNumber = 1;
        nextLoanNumber = 1;
    }
}