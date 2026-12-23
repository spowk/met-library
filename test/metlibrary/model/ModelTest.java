package metlibrary.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.Test;

import metlibrary.TestData;

/**
 * Unit tests for the model classes: validation, due dates, fines (polymorphism) and states.
 */
public class ModelTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private Book book() {
        return new Book("B000001", "Effective Java", "Joshua Bloch", "9780134685991");
    }

    private Journal journal() {
        return new Journal("J000001", "Journal of Object-Oriented Systems", "Dr Helen Carter", "2049-7318");
    }

    // ---------------------------------------------------------------- ISBN and ISSN

    /** A valid ISBN-13 with hyphens is accepted and stored as digits only. */
    @Test
    public void validIsbn13IsAccepted() {
        Book book = new Book("B1", "Effective Java", "Joshua Bloch", "978-0-13-468599-1");
        assertEquals("9780134685991", book.getStandardNumber());
    }

    /** A valid ISBN-10 is accepted. */
    @Test
    public void validIsbn10IsAccepted() {
        assertEquals("0201633612", Book.checkIsbn("0-201-63361-2"));
    }

    /** An ISBN-10 can end with X (= 10). */
    @Test
    public void isbn10EndingWithXIsAccepted() {
        assertEquals("080442957X", Book.checkIsbn("080442957x"));
    }

    /** A typing mistake in an ISBN is caught and the message says which digit is expected. */
    @Test
    public void isbnWithWrongCheckDigitIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Book.checkIsbn("9780134685992"));
        assertTrue(e.getMessage().contains("must be 1"));
    }

    /** An ISBN with the wrong number of digits is rejected. */
    @Test
    public void isbnWithWrongLengthIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Book.checkIsbn("12345"));
        assertTrue(e.getMessage().contains("10 or 13"));
    }

    /** A valid ISSN is stored in the form NNNN-NNNN. */
    @Test
    public void validIssnIsFormatted() {
        assertEquals("2049-7318", Journal.checkIssn("20497318"));
        assertEquals("1234-432X", Journal.checkIssn("1234-432x"));
    }

    /** A wrong ISSN check digit is rejected and the message gives the right one. */
    @Test
    public void issnWithWrongCheckDigitIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Journal.checkIssn("1234-4321"));
        assertTrue(e.getMessage().contains("must be X"));
    }

    // ---------------------------------------------------------------- due dates and fines

    /** Every item is due 14 days after it was borrowed. */
    @Test
    public void dueDateIs14DaysAfterTheLoan() {
        assertEquals(DAY.plusDays(14), book().calculateDueDate(DAY));
        assertEquals(DAY.plusDays(14), journal().calculateDueDate(DAY));
    }

    /** Polymorphism: the same call gives a different fine for a book and a journal. */
    @Test
    public void bookAndJournalHaveDifferentFines() {
        List<LibraryItem> items = List.of(book(), journal());
        assertEquals(new BigDecimal("1.20"), items.get(0).calculateFine(6));   // 6 x 0.20
        assertEquals(new BigDecimal("3.00"), items.get(1).calculateFine(6));   // 6 x 0.50
    }

    /** No fine when the item is returned on time (boundary: 0 days late). */
    @Test
    public void noFineWhenOnTime() {
        assertEquals(new BigDecimal("0.00"), book().calculateFine(0));
        assertEquals(new BigDecimal("0.00"), book().calculateFine(-3));
    }

    /** The fine for one loan is never more than 10.00. */
    @Test
    public void fineIsCappedAtTen() {
        assertEquals(new BigDecimal("10.00"), journal().calculateFine(100));
        assertEquals(new BigDecimal("10.00"), book().calculateFine(50));   // exactly 10.00 at 50 days
    }

    // ---------------------------------------------------------------- item and loan states

    /** An item cannot be lent twice. */
    @Test
    public void itemCannotBeLentTwice() {
        Book book = book();
        book.markOnLoan();
        assertFalse(book.isAvailable());
        assertThrows(IllegalStateException.class, book::markOnLoan);
    }

    /** An item marked unavailable cannot be lent, and an item on loan cannot be marked unavailable. */
    @Test
    public void unavailableRules() {
        Book damaged = book();
        damaged.setOutOfService(true);
        assertEquals("Unavailable", damaged.getStatus());
        assertThrows(IllegalStateException.class, damaged::markOnLoan);

        Book lent = book();
        lent.markOnLoan();
        assertThrows(IllegalStateException.class, () -> lent.setOutOfService(true));
    }

    /** Boundary: a loan is not overdue on its due date, only the day after. */
    @Test
    public void loanIsOverdueOnlyAfterTheDueDate() {
        Loan loan = new Loan("LN1", "B1", "M1", DAY, DAY.plusDays(14));
        assertFalse(loan.isOverdue(DAY.plusDays(14)));
        assertTrue(loan.isOverdue(DAY.plusDays(15)));
        assertEquals(6, loan.getDaysLate(DAY.plusDays(20)));
    }

    /** A returned loan keeps its fine and is no longer overdue. */
    @Test
    public void returnedLoanKeepsItsFine() {
        Loan loan = new Loan("LN1", "B1", "M1", DAY, DAY.plusDays(14));
        loan.markReturned(DAY.plusDays(20), new BigDecimal("1.20"));
        assertFalse(loan.isActive());
        assertFalse(loan.isOverdue(DAY.plusDays(30)));
        assertEquals(new BigDecimal("1.20"), loan.getFine());
        assertThrows(IllegalStateException.class, () -> loan.markReturned(DAY.plusDays(21), BigDecimal.ZERO));
    }

    // ---------------------------------------------------------------- members

    /** The e-mail must be in the form name@domain.extension. */
    @Test
    public void emailNeedsAnExtension() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudentMember("M1", "user", TestData.HASH, "User", "user@example"));
        StudentMember ok = new StudentMember("M1", "user", TestData.HASH, "User", "user@example.com");
        assertEquals("user@example.com", ok.getEmail());
    }

    /** Fines add up, and a payment cannot be more than the amount owed. */
    @Test
    public void finesAndPayments() {
        StudentMember member = new StudentMember("M1", "user", TestData.HASH, "User", "user@example.com");
        member.addFine(new BigDecimal("1.20"));
        member.addFine(new BigDecimal("3.20"));
        assertEquals(new BigDecimal("4.40"), member.getFinesOwed());
        member.payFine(new BigDecimal("2.00"));
        assertEquals(new BigDecimal("2.40"), member.getFinesOwed());
        assertThrows(IllegalArgumentException.class, () -> member.payFine(new BigDecimal("100")));
        assertThrows(IllegalArgumentException.class, () -> member.payFine(BigDecimal.ZERO));
    }

    /** A block needs a reason, and unblocking clears it. */
    @Test
    public void blockNeedsAReason() {
        StudentMember member = new StudentMember("M1", "user", TestData.HASH, "User", "user@example.com");
        assertThrows(IllegalArgumentException.class, () -> member.block(" "));
        member.block("damaged books");
        assertTrue(member.isBlocked());
        member.unblock();
        assertFalse(member.isBlocked());
        assertEquals("", member.getBlockReason());
    }

    /** Money accepts a comma or a point and is shown with the euro sign. */
    @Test
    public void moneyParseAndFormat() {
        assertEquals(new BigDecimal("1.20"), Money.parse("1,2"));
        assertEquals(new BigDecimal("2.50"), Money.parse("€2.50"));
        assertEquals("€1.20", Money.format(new BigDecimal("1.2")));
        assertThrows(IllegalArgumentException.class, () -> Money.parse("abc"));
    }
}
