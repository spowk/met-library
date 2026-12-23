package metlibrary.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Abstract parent class for all items in the library catalogue.
 * Book and Journal extend this class.
 */
public abstract class LibraryItem {

    /** Number of days an item can be borrowed. */
    public static final int LOAN_PERIOD_DAYS = 14;

    /** Highest fine that can be charged for one loan. */
    public static final BigDecimal MAX_FINE = new BigDecimal("10.00");

    private final String itemId;    // unique ID, never changes
    private String title;
    private boolean available;      // true = not on loan, false = on loan
    private boolean outOfService;   // true = librarian marked it unavailable (e.g. damaged)

    /**
     * Creates a new library item. New items are always available.
     *
     * @param itemId unique ID of the item
     * @param title  title of the item
     */
    protected LibraryItem(String itemId, String title) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Item ID cannot be empty.");
        }
        this.itemId = itemId;
        setTitle(title);
        this.available = true;
        this.outOfService = false;
    }

    /**
     * Returns the author (for a book) or the editor (for a journal).
     *
     * @return the author or editor
     */
    public abstract String getCreator();

    /**
     * Returns the ISBN (for a book) or the ISSN (for a journal).
     *
     * @return the ISBN or ISSN
     */
    public abstract String getStandardNumber();

    /**
     * Returns the type of the item, e.g. "Book" or "Journal".
     *
     * @return the item type
     */
    public abstract String getType();

    /**
     * Returns the fine for each day this item is returned late.
     * Each type of item has its own rate.
     *
     * @return the fine per day
     */
    public abstract BigDecimal getDailyFineRate();

    /**
     * Calculates the due date of a loan.
     *
     * @param loanDate the date the item was borrowed
     * @return the date the item must be returned
     */
    public LocalDate calculateDueDate(LocalDate loanDate) {
        return loanDate.plusDays(LOAN_PERIOD_DAYS);
    }

    /**
     * Calculates the fine for a late return: daily rate x days late, but never more than MAX_FINE.
     * The rate comes from the subclass (polymorphism), so this one method works for every type.
     *
     * @param daysLate number of days after the due date (0 or less = on time)
     * @return the fine with two decimals
     */
    public BigDecimal calculateFine(long daysLate) {
        if (daysLate <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal fine = getDailyFineRate().multiply(BigDecimal.valueOf(daysLate));
        return fine.min(MAX_FINE).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Marks the item as borrowed.
     *
     * @throws IllegalStateException if the item is unavailable or already on loan
     */
    public void markOnLoan() {
        if (outOfService) {
            throw new IllegalStateException("'" + title + "' is marked as unavailable and cannot be borrowed.");
        }
        if (!available) {
            throw new IllegalStateException("Item " + itemId + " is already on loan.");
        }
        available = false;
    }

    /**
     * Marks the item as returned to the shelf.
     */
    public void markAvailable() {
        available = true;
    }

    /**
     * Marks the item as unavailable (for example damaged or being repaired), or available again.
     *
     * @param outOfService true to make the item unavailable, false to make it available again
     * @throws IllegalStateException if the item is on loan
     */
    public void setOutOfService(boolean outOfService) {
        if (outOfService && !available) {
            throw new IllegalStateException("'" + title + "' is on loan and cannot be marked as unavailable.");
        }
        this.outOfService = outOfService;
    }

    /**
     * Checks if the librarian marked the item as unavailable.
     *
     * @return true if the item is unavailable
     */
    public boolean isOutOfService() {
        return outOfService;
    }

    /**
     * Returns the status as text for the screen.
     *
     * @return "Available", "On loan" or "Unavailable"
     */
    public String getStatus() {
        if (outOfService) {
            return "Unavailable";
        }
        return available ? "Available" : "On loan";
    }

    /**
     * Returns the unique ID of the item.
     *
     * @return the item ID
     */
    public String getItemId() {
        return itemId;
    }

    /**
     * Returns the title of the item.
     *
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Changes the title of the item.
     *
     * @param title the new title
     * @throws IllegalArgumentException if the title is empty
     */
    public final void setTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title cannot be empty.");
        }
        this.title = title.trim();
    }

    /**
     * Checks if the item is not on loan.
     *
     * @return true if not on loan, false if on loan
     */
    public boolean isAvailable() {
        return available;
    }
}