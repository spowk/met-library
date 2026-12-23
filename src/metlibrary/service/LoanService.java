package metlibrary.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.model.User;

/**
 * Rules for borrowing and returning items, including fines for late returns.
 */
public class LoanService {

    private final LibraryRepository repository;

    /**
     * Creates the service.
     *
     * @param repository the shared data store
     */
    public LoanService(LibraryRepository repository) {
        this.repository = repository;
    }

    /**
     * Lends an item to a student. The loan date is today and the due date
     * is calculated by the item.
     *
     * @param actor    the logged-in user (must be a librarian)
     * @param memberId ID of the student
     * @param itemId   ID of the item
     * @return the new loan
     */
    public Loan borrowItem(User actor, String memberId, String itemId) {
        requireLibrarian(actor);
        // Lock the repository so the check and the update happen as one step
        synchronized (repository) {
            if (!(repository.findUser(memberId) instanceof StudentMember)) {
                throw new IllegalArgumentException("No student member with ID " + memberId + ".");
            }
            LibraryItem item = repository.findItem(itemId);
            if (item == null) {
                throw new IllegalArgumentException("No item with ID " + itemId + ".");
            }
            if (!item.isAvailable()) {
                throw new IllegalStateException("'" + item.getTitle() + "' is already on loan.");
            }
            LocalDate today = LocalDate.now();
            Loan loan = new Loan(repository.nextLoanId(), itemId, memberId, today, item.calculateDueDate(today));
            item.markOnLoan();
            repository.addLoan(loan);
            return loan;
        }
    }

    /**
     * Records the return of an item. If it is late, the item calculates the fine
     * (each type has its own rate) and the fine is added to the member's balance.
     *
     * @param actor  the logged-in user (must be a librarian)
     * @param itemId ID of the returned item
     * @return the closed loan (with the fine that was charged)
     */
    public Loan returnItem(User actor, String itemId) {
        requireLibrarian(actor);
        synchronized (repository) {
            Loan loan = repository.findActiveLoanForItem(itemId);
            if (loan == null) {
                throw new IllegalStateException("Item " + itemId + " is not on loan.");
            }
            LibraryItem item = repository.findItem(itemId);
            LocalDate today = LocalDate.now();
            BigDecimal fine = item.calculateFine(loan.getDaysLate(today));   // polymorphism

            loan.markReturned(today, fine);
            item.markAvailable();
            if (fine.signum() > 0 && repository.findUser(loan.getMemberId()) instanceof StudentMember member) {
                member.addFine(fine);
            }
            return loan;
        }
    }

    /**
     * Deletes a loan record, for example one that was entered by mistake.
     * If the loan is still active, the item goes back on the shelf.
     *
     * @param actor  the logged-in user (must be a librarian)
     * @param loanId ID of the loan to delete
     */
    public void deleteLoan(User actor, String loanId) {
        requireLibrarian(actor);
        synchronized (repository) {
            Loan loan = repository.findLoan(loanId);
            if (loan == null) {
                throw new IllegalArgumentException("No loan with ID " + loanId + ".");
            }
            if (loan.isActive()) {
                LibraryItem item = repository.findItem(loan.getItemId());
                if (item != null) {
                    item.markAvailable();
                }
            }
            repository.removeLoan(loanId);
        }
    }

    /**
     * Returns all loans that are overdue today.
     *
     * @return the overdue loans
     */
    public List<Loan> getOverdueLoans() {
        LocalDate today = LocalDate.now();
        List<Loan> overdue = new ArrayList<>();
        for (Loan loan : repository.getAllLoans()) {
            if (loan.isOverdue(today)) {
                overdue.add(loan);
            }
        }
        return overdue;
    }

    /**
     * Returns the borrowing history of one student.
     * A student can only see their own history; a librarian can see anyone's.
     *
     * @param actor    the logged-in user
     * @param memberId ID of the student
     * @return all loans of the student
     */
    public List<Loan> getLoansForMember(User actor, String memberId) {
        if (!actor.canManageLibrary() && !actor.getUserId().equals(memberId)) {
            throw new SecurityException("You can only see your own loans.");
        }
        List<Loan> result = new ArrayList<>();
        for (Loan loan : repository.getAllLoans()) {
            if (loan.getMemberId().equals(memberId)) {
                result.add(loan);
            }
        }
        return result;
    }

    private void requireLibrarian(User actor) {
        if (actor == null || !actor.canManageLibrary()) {
            throw new SecurityException("Only librarians can manage loans.");
        }
    }
}