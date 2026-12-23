package metlibrary.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import metlibrary.model.Book;
import metlibrary.model.Journal;
import metlibrary.model.Librarian;
import metlibrary.model.LibraryItem;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;
import metlibrary.persistence.CsvDataStore;
import metlibrary.security.PasswordHasher;

/**
 * Creates all services and connects them to the shared repository and the data files.
 * The GUI gets everything it needs from this one object.
 */
public class LibraryServices {

    private final LibraryRepository repository = LibraryRepository.getInstance();
    private final CsvDataStore dataStore;
    private final CatalogueService catalogue;
    private final LoanService loans;
    private final MemberService members;
    private final AuthService auth;

    /**
     * Creates all services.
     *
     * @param dataFolder the folder where the CSV files are kept
     */
    public LibraryServices(Path dataFolder) {
        this.dataStore = new CsvDataStore(dataFolder);
        this.catalogue = new CatalogueService(repository);
        this.loans = new LoanService(repository);
        this.members = new MemberService(repository);
        this.auth = new AuthService(repository);
    }

    /**
     * Loads the data files. On the very first start, sample data is created instead.
     *
     * @throws IOException if the files cannot be read
     */
    public void start() throws IOException {
        if (dataStore.hasData()) {
            dataStore.load(repository);
        } else {
            createSampleData();
            save();
        }
    }

    /**
     * Saves all data to the CSV files.
     *
     * @throws IOException if the files cannot be written
     */
    public void save() throws IOException {
        dataStore.save(repository);
    }

    // First start only: one librarian, two students, a few items and a few loans
    // (some overdue, one returned late with a fine) to try the program with.
    // The demo passwords follow the same password rules as everyone else.
    private void createSampleData() {
        repository.addUser(new Librarian("LIB001", "librarian",
                PasswordHasher.hash("Library2026!".toCharArray()), "Anna Petrou"));
        StudentMember maria = new StudentMember(repository.nextMemberId(), "maria.k",
                PasswordHasher.hash("Student2026!".toCharArray()), "Maria Kosta", "maria.k@student.example.com");
        StudentMember nikos = new StudentMember(repository.nextMemberId(), "nikos.g",
                PasswordHasher.hash("Student2026!".toCharArray()), "Nikos Georgiou", "nikos.g@student.example.com");
        repository.addUser(maria);
        repository.addUser(nikos);

        Book effectiveJava = new Book(repository.nextItemId("B"), "Effective Java", "Joshua Bloch", "9780134685991");
        Book cleanCode = new Book(repository.nextItemId("B"), "Clean Code", "Robert C. Martin", "9780132350884");
        Book designPatterns = new Book(repository.nextItemId("B"), "Design Patterns", "Erich Gamma et al.", "9780201633610");
        Book concurrency = new Book(repository.nextItemId("B"), "Java Concurrency in Practice", "Brian Goetz", "9780321349606");
        Journal ooJournal = new Journal(repository.nextItemId("J"), "Journal of Object-Oriented Systems",
                "Dr Helen Carter", "2049-7318");
        Journal designQuarterly = new Journal(repository.nextItemId("J"), "Software Design Quarterly",
                "Prof. Andreas Vlachos", "2051-1183");
        repository.addItem(effectiveJava);
        repository.addItem(cleanCode);
        repository.addItem(designPatterns);
        repository.addItem(concurrency);
        repository.addItem(ooJournal);
        repository.addItem(designQuarterly);

        LocalDate today = LocalDate.now();
        // Items that are out now
        addActiveLoan(cleanCode, maria, today.minusDays(30));    // 16 days overdue
        addActiveLoan(concurrency, nikos, today.minusDays(20));  // 6 days overdue
        addActiveLoan(ooJournal, maria, today.minusDays(5));     // on loan, not overdue yet

        // Borrowing history
        addReturnedLoan(designPatterns, nikos, today.minusDays(60), today.minusDays(50));  // on time, no fine
        addReturnedLoan(effectiveJava, maria, today.minusDays(40), today.minusDays(20));   // 6 days late: 1.20
    }

    // Creates an active loan that started on the given date
    private void addActiveLoan(LibraryItem item, StudentMember member, LocalDate loanDate) {
        Loan loan = new Loan(repository.nextLoanId(), item.getItemId(), member.getUserId(),
                loanDate, item.calculateDueDate(loanDate));
        item.markOnLoan();
        repository.addLoan(loan);
    }

    // Creates a loan that was already returned; a late return charges the fine to the member
    private void addReturnedLoan(LibraryItem item, StudentMember member, LocalDate loanDate, LocalDate returnDate) {
        Loan loan = new Loan(repository.nextLoanId(), item.getItemId(), member.getUserId(),
                loanDate, item.calculateDueDate(loanDate));
        long daysLate = Math.max(0, ChronoUnit.DAYS.between(loan.getDueDate(), returnDate));
        BigDecimal fine = item.calculateFine(daysLate);
        loan.markReturned(returnDate, fine);
        member.addFine(fine);
        repository.addLoan(loan);
    }

    /**
     * Returns the catalogue service.
     *
     * @return the catalogue service
     */
    public CatalogueService getCatalogue() {
        return catalogue;
    }

    /**
     * Returns the loan service.
     *
     * @return the loan service
     */
    public LoanService getLoans() {
        return loans;
    }

    /**
     * Returns the member service.
     *
     * @return the member service
     */
    public MemberService getMembers() {
        return members;
    }

    /**
     * Returns the login service.
     *
     * @return the login service
     */
    public AuthService getAuth() {
        return auth;
    }

    /**
     * Returns the shared repository.
     *
     * @return the repository
     */
    public LibraryRepository getRepository() {
        return repository;
    }
}