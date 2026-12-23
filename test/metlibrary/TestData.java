package metlibrary;

import java.nio.file.Path;
import java.time.LocalDate;

import metlibrary.model.Book;
import metlibrary.model.Journal;
import metlibrary.model.Librarian;
import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.security.PasswordHasher;
import metlibrary.service.LibraryRepository;
import metlibrary.service.LibraryServices;

/**
 * Helper methods that create test objects, so every test starts from a known state.
 */
public final class TestData {

    /** Password used by every test user. */
    public static final String PASSWORD = "Secret123!";

    /** Hash of PASSWORD. Hashing is slow on purpose, so it is done only once for all tests. */
    public static final String HASH = PasswordHasher.hash(PASSWORD.toCharArray());

    private TestData() {
    }

    /**
     * Creates the services with an empty repository.
     *
     * @param dataFolder folder for the CSV files
     * @return the services
     */
    public static LibraryServices emptyServices(Path dataFolder) {
        LibraryServices services = new LibraryServices(dataFolder);
        services.getRepository().clear();   // the repository is a Singleton, so empty it before each test
        return services;
    }

    /**
     * Adds a librarian.
     *
     * @param repository the repository
     * @return the librarian
     */
    public static Librarian addLibrarian(LibraryRepository repository) {
        Librarian librarian = new Librarian("LIB001", "librarian", HASH, "Anna Petrou");
        repository.addUser(librarian);
        return librarian;
    }

    /**
     * Adds a student member.
     *
     * @param repository the repository
     * @param username   the username
     * @return the student
     */
    public static StudentMember addStudent(LibraryRepository repository, String username) {
        StudentMember student = new StudentMember(repository.nextMemberId(), username, HASH,
                "Student " + username, username + "@student.example.com");
        repository.addUser(student);
        return student;
    }

    /**
     * Adds a book with a valid ISBN.
     *
     * @param repository the repository
     * @return the book
     */
    public static Book addBook(LibraryRepository repository) {
        Book book = new Book(repository.nextItemId("B"), "Effective Java", "Joshua Bloch", "9780134685991");
        repository.addItem(book);
        return book;
    }

    /**
     * Adds a journal with a valid ISSN.
     *
     * @param repository the repository
     * @return the journal
     */
    public static Journal addJournal(LibraryRepository repository) {
        Journal journal = new Journal(repository.nextItemId("J"), "Journal of Object-Oriented Systems",
                "Dr Helen Carter", "2049-7318");
        repository.addItem(journal);
        return journal;
    }

    /**
     * Adds an active loan that started some days ago (the services only lend "today").
     *
     * @param repository the repository
     * @param item       the borrowed item
     * @param member     the student
     * @param daysAgo    how many days ago the item was borrowed
     * @return the loan
     */
    public static Loan addLoanStartedDaysAgo(LibraryRepository repository, LibraryItem item,
            StudentMember member, int daysAgo) {
        LocalDate loanDate = LocalDate.now().minusDays(daysAgo);
        Loan loan = new Loan(repository.nextLoanId(), item.getItemId(), member.getUserId(),
                loanDate, item.calculateDueDate(loanDate));
        item.markOnLoan();
        repository.addLoan(loan);
        return loan;
    }
}
