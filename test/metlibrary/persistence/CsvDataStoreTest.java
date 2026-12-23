package metlibrary.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
import metlibrary.service.LibraryRepository;
import metlibrary.service.LibraryServices;

/**
 * Tests that all data survives saving to the CSV files and loading it back.
 */
public class CsvDataStoreTest {

    /** A new empty folder for every test. */
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private Path dataFolder;
    private LibraryServices services;
    private LibraryRepository repository;

    /** Starts every test with an empty library. */
    @Before
    public void setUp() {
        dataFolder = folder.getRoot().toPath().resolve("data");
        services = TestData.emptyServices(dataFolder);
        repository = services.getRepository();
    }

    /** Everything is saved and loaded back: also text with commas and quotes, blocks, fines and loans. */
    @Test
    public void saveAndLoadKeepsEverything() throws IOException {
        Librarian librarian = TestData.addLibrarian(repository);
        StudentMember maria = TestData.addStudent(repository, "maria.k");
        Book book = new Book(repository.nextItemId("B"), "Design Patterns: \"Elements\", Reusable OO",
                "Gamma, Helm, Johnson, Vlissides", "9780201633610");
        repository.addItem(book);
        Journal journal = TestData.addJournal(repository);
        journal.setOutOfService(true);
        services.getMembers().banMember(librarian, maria.getUserId(), "damaged books, twice");
        maria.addFine(new BigDecimal("2.40"));

        TestData.addLoanStartedDaysAgo(repository, book, maria, 20);
        services.getLoans().returnItem(librarian, book.getItemId());          // returned late: fine 1.20
        services.getLoans().borrowItem(librarian, maria.getUserId(), book.getItemId());   // on loan again

        services.save();
        repository.clear();
        new CsvDataStore(dataFolder).load(repository);

        LibraryItem loadedBook = repository.findItem(book.getItemId());
        assertEquals("Design Patterns: \"Elements\", Reusable OO", loadedBook.getTitle());
        assertEquals("Gamma, Helm, Johnson, Vlissides", loadedBook.getCreator());
        assertFalse(loadedBook.isAvailable());                                 // the active loan was restored
        assertTrue(repository.findItem(journal.getItemId()).isOutOfService());

        StudentMember loadedMaria = (StudentMember) repository.findUser(maria.getUserId());
        assertEquals("Banned by librarian: damaged books, twice", loadedMaria.getBlockReason());
        assertEquals(new BigDecimal("3.60"), loadedMaria.getFinesOwed());     // 2.40 + 1.20
        assertEquals(librarian.getPasswordHash(), repository.findUser("LIB001").getPasswordHash());

        List<Loan> loans = repository.getAllLoans();
        assertEquals(2, loans.size());
        assertEquals(new BigDecimal("1.20"), loans.get(0).getFine());
        assertTrue(loans.get(1).isActive());
    }

    /** The first start creates sample data and the three files. */
    @Test
    public void firstStartCreatesSampleData() throws IOException {
        services.start();
        assertTrue(Files.exists(dataFolder.resolve("items.csv")));
        assertTrue(Files.exists(dataFolder.resolve("users.csv")));
        assertTrue(Files.exists(dataFolder.resolve("loans.csv")));
        assertFalse(repository.getAllItems().isEmpty());
        assertEquals(2, services.getLoans().getOverdueLoans().size());
    }

    /** A damaged file is reported instead of being loaded silently. */
    @Test
    public void damagedFileIsReported() throws IOException {
        Files.createDirectories(dataFolder);
        Files.write(dataFolder.resolve("items.csv"),
                List.of("Book,B000001,Some Book,Some Author,7777777777777,false"), StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> services.start());
    }

    /** Saving writes the real files and leaves no temporary files behind. */
    @Test
    public void saveLeavesNoTemporaryFiles() throws IOException {
        TestData.addBook(repository);
        services.save();
        try (var files = Files.list(dataFolder)) {
            assertTrue(files.noneMatch(f -> f.toString().endsWith(".tmp")));
        }
    }
}
