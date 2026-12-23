package metlibrary;

import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

import metlibrary.model.ModelTest;
import metlibrary.persistence.CsvDataStoreTest;
import metlibrary.service.AuthServiceTest;
import metlibrary.service.ConcurrencyTest;
import metlibrary.service.ServiceTest;

/**
 * Runs all the automated tests and prints one line per test (PASS or FAIL) and a summary.
 * Started by build.bat; it can also be run on its own.
 */
public final class TestRunner {

    private TestRunner() {
    }

    /**
     * Runs all tests.
     *
     * @param args not used
     */
    public static void main(String[] args) {
        JUnitCore junit = new JUnitCore();
        junit.addListener(new RunListener() {
            private boolean failed;

            @Override
            public void testStarted(Description description) {
                failed = false;
            }

            @Override
            public void testFailure(Failure failure) {
                failed = true;
                System.out.println("  FAIL " + failure.getDescription().getDisplayName() + ": " + failure.getMessage());
            }

            @Override
            public void testFinished(Description description) {
                if (!failed) {
                    System.out.println("  PASS " + description.getClassName().replace("metlibrary.", "")
                            + "." + description.getMethodName());
                }
            }
        });

        Result result = junit.run(ModelTest.class, ServiceTest.class, AuthServiceTest.class,
                CsvDataStoreTest.class, ConcurrencyTest.class);

        System.out.println();
        System.out.printf("Tests run: %d, Passed: %d, Failed: %d, Time: %.1f s%n", result.getRunCount(),
                result.getRunCount() - result.getFailureCount(), result.getFailureCount(),
                result.getRunTime() / 1000.0);
        System.out.println(result.wasSuccessful() ? "RESULT: ALL TESTS PASSED" : "RESULT: SOME TESTS FAILED");
        System.exit(result.wasSuccessful() ? 0 : 1);
    }
}
