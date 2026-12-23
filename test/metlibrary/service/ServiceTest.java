package metlibrary.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import metlibrary.TestData;
import metlibrary.model.Book;
import metlibrary.model.Journal;
import metlibrary.model.Librarian;
import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;

/**
 * Integration tests for the services working together with the shared repository:
 * catalogue, members and loans.
 */
public class ServiceTest {

    /** A new empty folder for every test. */
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private LibraryServices services;
    private LibraryRepository repository;
    private Librarian librarian;
    private StudentMember maria;
    private StudentMember nikos;
    private Book book;
    private Journal journal;

    /** Creates a small library before every test. */
    @Before
    public void setUp() {
        services = TestData.emptyServices(folder.getRoot().toPath());
        repository = services.getRepository();
        librarian = TestData.addLibrarian(repository);
        maria = TestData.addStudent(repository, "maria.k");
        nikos = TestData.addStudent(repository, "nikos.g");
        book = TestData.addBook(repository);
        journal = TestData.addJournal(repository);
    }

    // ---------------------------------------------------------------- loans

    /** Normal case: a librarian lends an item and takes it back on time. */
    @Test
    public void borrowAndReturnOnTime() {
        Loan loan = services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        assertEquals(LocalDate.now(), loan.getLoanDate());
        assertEquals(LocalDate.now().plusDays(14), loan.getDueDate());
        assertFalse(book.isAvailable());

        Loan returned = services.getLoans().returnItem(librarian, book.getItemId());
        assertTrue(book.isAvailable());
        assertEquals(new BigDecimal("0.00"), returned.getFine());
        assertEquals(new BigDecimal("0.00"), maria.getFinesOwed());
    }

    /** The same copy cannot be lent to two members. */
    @Test
    public void secondLoanOfTheSameItemIsRefused() {
        services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        assertThrows(IllegalStateException.class,
                () -> services.getLoans().borrowItem(librarian, nikos.getUserId(), book.getItemId()));
    }

    /** A student cannot issue loans, even by calling the service directly. */
    @Test
    public void studentCannotIssueLoans() {
        assertThrows(SecurityException.class,
                () -> services.getLoans().borrowItem(maria, maria.getUserId(), book.getItemId()));
    }

    /** Unknown IDs are reported and nothing changes. */
    @Test
    public void unknownIdsAreRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> services.getLoans().borrowItem(librarian, "M99999", book.getItemId()));
        assertThrows(IllegalArgumentException.class,
                () -> services.getLoans().borrowItem(librarian, maria.getUserId(), "B999999"));
        assertTrue(repository.getAllLoans().isEmpty());
    }

    /** A late book is charged 0.20 a day, and the fine goes to the member's balance. */
    @Test
    public void lateBookChargesAFine() {
        TestData.addLoanStartedDaysAgo(repository, book, maria, 20);   // due 6 days ago
        Loan returned = services.getLoans().returnItem(librarian, book.getItemId());
        assertEquals(new BigDecimal("1.20"), returned.getFine());
        assertEquals(new BigDecimal("1.20"), maria.getFinesOwed());
    }

    /** A late journal costs more than a late book (0.50 a day). */
    @Test
    public void lateJournalCostsMore() {
        TestData.addLoanStartedDaysAgo(repository, journal, maria, 20);   // due 6 days ago
        Loan returned = services.getLoans().returnItem(librarian, journal.getItemId());
        assertEquals(new BigDecimal("3.00"), returned.getFine());
    }

    /** The overdue list contains only the loans that are late today. */
    @Test
    public void overdueListContainsOnlyLateLoans() {
        TestData.addLoanStartedDaysAgo(repository, book, maria, 20);                     // late
        services.getLoans().borrowItem(librarian, nikos.getUserId(), journal.getItemId());   // not late
        List<Loan> overdue = services.getLoans().getOverdueLoans();
        assertEquals(1, overdue.size());
        assertEquals(book.getItemId(), overdue.get(0).getItemId());
    }

    /** A student can read their own loans but not another student's. */
    @Test
    public void studentSeesOnlyOwnLoans() {
        services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        assertEquals(1, services.getLoans().getLoansForMember(maria, maria.getUserId()).size());
        assertThrows(SecurityException.class,
                () -> services.getLoans().getLoansForMember(maria, nikos.getUserId()));
    }

    /** Deleting an active loan puts the item back on the shelf. */
    @Test
    public void deletingAnActiveLoanFreesTheItem() {
        Loan loan = services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        services.getLoans().deleteLoan(librarian, loan.getLoanId());
        assertTrue(book.isAvailable());
        assertTrue(repository.getAllLoans().isEmpty());
    }

    // ---------------------------------------------------------------- catalogue

    /** New items get the next ID with the right prefix. */
    @Test
    public void addedItemsGetIds() {
        Book added = services.getCatalogue().addBook(librarian, "Clean Code", "Robert C. Martin", "9780132350884");
        assertTrue(added.getItemId().startsWith("B"));
        assertEquals(added, repository.findItem(added.getItemId()));
    }

    /** An item on loan cannot be removed. */
    @Test
    public void itemOnLoanCannotBeRemoved() {
        services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        assertThrows(IllegalStateException.class,
                () -> services.getCatalogue().removeItem(librarian, book.getItemId()));
    }

    /** A wrong ISBN in an edit changes nothing at all (not even the title). */
    @Test
    public void failedEditChangesNothing() {
        assertThrows(IllegalArgumentException.class, () -> services.getCatalogue()
                .editItem(librarian, book.getItemId(), "New title", "New author", "9780134685992"));
        assertEquals("Effective Java", book.getTitle());
        assertEquals("Joshua Bloch", book.getCreator());
    }

    /** Search by title, author/editor and ID; not case-sensitive and matches part of the text. */
    @Test
    public void searchByEachField() {
        CatalogueService catalogue = services.getCatalogue();
        assertEquals(1, catalogue.search(CatalogueService.SearchBy.TITLE, "effective").size());
        assertEquals(1, catalogue.search(CatalogueService.SearchBy.AUTHOR_OR_EDITOR, "carter").size());
        assertEquals(1, catalogue.search(CatalogueService.SearchBy.ITEM_ID, journal.getItemId()).size());
        assertEquals(2, catalogue.search(CatalogueService.SearchBy.TITLE, "").size());
        assertTrue(catalogue.search(CatalogueService.SearchBy.TITLE, "python").isEmpty());
    }

    /** Polymorphism through the service: the search works the same for books and journals. */
    @Test
    public void searchResultsMixBooksAndJournals() {
        for (LibraryItem item : services.getCatalogue().search(CatalogueService.SearchBy.TITLE, "")) {
            assertFalse(item.getCreator().isBlank());
        }
    }

    // ---------------------------------------------------------------- members

    /** A weak password is refused and the message lists what is missing. */
    @Test
    public void weakPasswordIsRefused() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> MemberService.checkPasswordStrength("12345678".toCharArray()));
        assertTrue(e.getMessage().contains("a capital letter"));
        assertTrue(e.getMessage().contains("a symbol"));
        MemberService.checkPasswordStrength("1234Aa$$".toCharArray());   // strong enough: no exception
    }

    /** A new member gets an ID and a hashed password; the same username cannot be used twice. */
    @Test
    public void addMemberAndRefuseDuplicateUsername() {
        StudentMember added = services.getMembers().addMember(librarian, "eleni.p",
                "Strong#Pass1".toCharArray(), "Eleni P", "eleni@student.example.com");
        assertTrue(added.getUserId().startsWith("M"));
        assertFalse(added.getPasswordHash().contains("Strong#Pass1"));
        assertThrows(IllegalArgumentException.class, () -> services.getMembers().addMember(librarian, "maria.k",
                "Strong#Pass1".toCharArray(), "Another Maria", "other@student.example.com"));
    }

    /** A member who still has items cannot be deleted. */
    @Test
    public void memberWithItemsCannotBeDeleted() {
        services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());
        assertThrows(IllegalStateException.class,
                () -> services.getMembers().deleteMember(librarian, maria.getUserId()));
        services.getMembers().deleteMember(librarian, nikos.getUserId());   // nikos has nothing: allowed
        assertEquals(null, repository.findUser(nikos.getUserId()));
    }

    /** Ban needs a reason, cannot be done twice, and unban removes it. */
    @Test
    public void banAndUnban() {
        services.getMembers().banMember(librarian, maria.getUserId(), "damaged books");
        assertEquals("Banned by librarian: damaged books", maria.getBlockReason());
        assertThrows(IllegalStateException.class,
                () -> services.getMembers().banMember(librarian, maria.getUserId(), "again"));
        assertThrows(IllegalArgumentException.class,
                () -> services.getMembers().banMember(librarian, nikos.getUserId(), ""));
        services.getMembers().unbanMember(librarian, maria.getUserId());
        assertFalse(maria.isBlocked());
    }

    /** A payment lowers the balance; paying more than owed is refused. */
    @Test
    public void recordPayment() {
        maria.addFine(new BigDecimal("4.40"));
        services.getMembers().recordPayment(librarian, maria.getUserId(), new BigDecimal("2.00"));
        assertEquals(new BigDecimal("2.40"), maria.getFinesOwed());
        assertThrows(IllegalArgumentException.class, () -> services.getMembers()
                .recordPayment(librarian, maria.getUserId(), new BigDecimal("5.00")));
    }
}
