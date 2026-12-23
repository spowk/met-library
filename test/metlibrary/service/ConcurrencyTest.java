package metlibrary.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import metlibrary.TestData;
import metlibrary.model.Book;
import metlibrary.model.Librarian;
import metlibrary.model.Loan;
import metlibrary.model.StudentMember;

/**
 * Tests that the data stays correct when many threads use the library at the same time.
 * All threads wait at a "starting line" (CountDownLatch) and start together, to cause
 * as much contention as possible. The tests check the result, not the timing.
 */
public class ConcurrencyTest {

    private static final int THREADS = 20;

    /** A new empty folder for every test. */
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private LibraryServices services;
    private LibraryRepository repository;
    private Librarian librarian;
    private ExecutorService pool;

    /** Creates the library and a pool of threads. */
    @Before
    public void setUp() {
        services = TestData.emptyServices(folder.getRoot().toPath());
        repository = services.getRepository();
        librarian = TestData.addLibrarian(repository);
        pool = Executors.newFixedThreadPool(THREADS);
    }

    /** Stops the threads after every test. */
    @After
    public void tearDown() throws InterruptedException {
        pool.shutdownNow();
        pool.awaitTermination(5, TimeUnit.SECONDS);
    }

    // Runs the same task in many threads that all start at the same moment
    private <T> List<Future<T>> runTogether(int count, Callable<T> task) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            results.add(pool.submit(() -> {
                start.await();   // wait at the starting line
                return task.call();
            }));
        }
        start.countDown();   // go!
        return results;
    }

    /** 20 librarians try to lend the same copy at the same moment: exactly one succeeds. */
    @Test
    public void onlyOneOfManySimultaneousLoansSucceeds() throws Exception {
        Book book = TestData.addBook(repository);
        List<StudentMember> students = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            students.add(TestData.addStudent(repository, "student" + i));
        }
        AtomicInteger next = new AtomicInteger();
        AtomicInteger successes = new AtomicInteger();

        List<Future<Boolean>> results = runTogether(THREADS, () -> {
            StudentMember student = students.get(next.getAndIncrement());
            try {
                services.getLoans().borrowItem(librarian, student.getUserId(), book.getItemId());
                successes.incrementAndGet();
                return true;
            } catch (IllegalStateException alreadyOnLoan) {
                return false;
            }
        });
        for (Future<Boolean> result : results) {
            result.get(10, TimeUnit.SECONDS);
        }

        assertEquals(1, successes.get());
        assertEquals(1, repository.getAllLoans().size());
    }

    /** Many items added at the same time all get different IDs and none is lost. */
    @Test
    public void parallelAddsGetUniqueIds() throws Exception {
        int perThread = 100;
        List<Future<List<String>>> results = runTogether(THREADS, () -> {
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < perThread; i++) {
                ids.add(services.getCatalogue().addBook(librarian, "Book " + i, "Author", "9780134685991").getItemId());
            }
            return ids;
        });
        Set<String> allIds = new HashSet<>();
        for (Future<List<String>> result : results) {
            allIds.addAll(result.get(10, TimeUnit.SECONDS));
        }
        assertEquals(THREADS * perThread, allIds.size());
        assertEquals(THREADS * perThread, repository.getAllItems().size());
    }

    /** Searching and reading loans while other threads lend and return items never fails. */
    @Test
    public void readsWhileOtherThreadsWrite() throws Exception {
        Book book = TestData.addBook(repository);
        StudentMember student = TestData.addStudent(repository, "reader");
        List<Future<Integer>> results = new ArrayList<>();

        // One thread keeps lending and returning the same book
        results.add(pool.submit(() -> {
            for (int i = 0; i < 300; i++) {
                services.getLoans().borrowItem(librarian, student.getUserId(), book.getItemId());
                services.getLoans().returnItem(librarian, book.getItemId());
            }
            return 0;
        }));
        // Other threads keep searching and reading the loans at the same time
        for (int t = 0; t < 5; t++) {
            results.add(pool.submit(() -> {
                int reads = 0;
                for (int i = 0; i < 300; i++) {
                    services.getCatalogue().search(CatalogueService.SearchBy.TITLE, "java");
                    for (Loan loan : repository.getAllLoans()) {
                        loan.getDueDate();
                    }
                    reads++;
                }
                return reads;
            }));
        }
        for (Future<Integer> result : results) {
            result.get(30, TimeUnit.SECONDS);   // throws if any thread failed
        }
        assertEquals(300, repository.getAllLoans().size());
        assertTrue(book.isAvailable());
    }
}
