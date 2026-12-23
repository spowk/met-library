package metlibrary.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * A loan of one library item to one student member.
 * A loan stays in the system after the item is returned, as borrowing history.
 */
public class Loan {

    private final String loanId;
    private final String itemId;
    private final String memberId;
    private final LocalDate loanDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;   // null while the item has not been returned
    private BigDecimal fine;        // fine charged on return (0 if on time)

    /**
     * Creates a new loan.
     *
     * @param loanId   unique ID of the loan
     * @param itemId   ID of the borrowed item
     * @param memberId ID of the student who borrowed it
     * @param loanDate date the item was borrowed
     * @param dueDate  date the item must be returned
     */
    public Loan(String loanId, String itemId, String memberId, LocalDate loanDate, LocalDate dueDate) {
        if (loanId == null || itemId == null || memberId == null || loanDate == null || dueDate == null) {
            throw new IllegalArgumentException("All loan details are required.");
        }
        if (dueDate.isBefore(loanDate)) {
            throw new IllegalArgumentException("Due date cannot be before the loan date.");
        }
        this.loanId = loanId;
        this.itemId = itemId;
        this.memberId = memberId;
        this.loanDate = loanDate;
        this.dueDate = dueDate;
        this.returnDate = null;
        this.fine = BigDecimal.ZERO.setScale(2);
    }

    /**
     * Checks if the item is still out (not returned yet).
     *
     * @return true if the loan is still active
     */
    public boolean isActive() {
        return returnDate == null;
    }

    /**
     * Checks if the loan is overdue on a given day.
     *
     * @param today the date to check against
     * @return true if the item is still out and the due date has passed
     */
    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueDate);
    }

    /**
     * Counts the days after the due date: up to the return date if returned, otherwise up to today.
     *
     * @param today today's date
     * @return the number of days late (0 if not late)
     */
    public long getDaysLate(LocalDate today) {
        LocalDate end = returnDate != null ? returnDate : today;
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }

    /**
     * Records that the item was returned, and the fine that was charged.
     *
     * @param date the date of the return
     * @param fine the fine charged (0 if on time)
     * @throws IllegalStateException if the item was already returned
     */
    public void markReturned(LocalDate date, BigDecimal fine) {
        if (!isActive()) {
            throw new IllegalStateException("Loan " + loanId + " is already closed.");
        }
        if (date == null) {
            throw new IllegalArgumentException("Return date is required.");
        }
        this.returnDate = date;
        this.fine = fine == null ? BigDecimal.ZERO.setScale(2) : fine;
    }

    /**
     * Returns the loan ID.
     *
     * @return the loan ID
     */
    public String getLoanId() {
        return loanId;
    }

    /**
     * Returns the ID of the borrowed item.
     *
     * @return the item ID
     */
    public String getItemId() {
        return itemId;
    }

    /**
     * Returns the ID of the student.
     *
     * @return the member ID
     */
    public String getMemberId() {
        return memberId;
    }

    /**
     * Returns the date the item was borrowed.
     *
     * @return the loan date
     */
    public LocalDate getLoanDate() {
        return loanDate;
    }

    /**
     * Returns the date the item must be returned.
     *
     * @return the due date
     */
    public LocalDate getDueDate() {
        return dueDate;
    }

    /**
     * Returns the date the item was returned.
     *
     * @return the return date, or null if not returned yet
     */
    public LocalDate getReturnDate() {
        return returnDate;
    }

    /**
     * Returns the fine charged when the item was returned.
     *
     * @return the fine (0 if on time or not returned yet)
     */
    public BigDecimal getFine() {
        return fine;
    }
}