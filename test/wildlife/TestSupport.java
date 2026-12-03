package wildlife;
/**
 * Minimal test harness (no external libraries are needed): named test cases,
 * assertion helpers and a pass/fail summary.
 */
public final class TestSupport {
    /** A test body that may throw any exception. */
    @FunctionalInterface
    public interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static int passed;
    private static int failed;

    private TestSupport() {
    }

    /** Runs one test case and prints [PASS] or [FAIL] with the reason. */
    public static void test(String id, String description, ThrowingRunnable body) {
        try {
            body.run();
            passed++;
            System.out.println("[PASS] " + id + " " + description);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + id + " " + description + " -> " + t);
        }
    }

    public static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " (expected " + expected + " but was " + actual + ")");
        }
    }
    /** Asserts that the body throws exactly the given exception type (or a subclass). */
    public static void assertThrows(Class<? extends Throwable> type, ThrowingRunnable body, String message) {
        try {
            body.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return;
            }
            throw new AssertionError(message + " (expected " + type.getSimpleName() + " but got " + t + ")");
        }
        throw new AssertionError(message + " (expected " + type.getSimpleName() + " but nothing was thrown)");
    }
    /** Prints the summary line and returns the number of failures. */
    public static int summary() {
        System.out.println("\nResult: " + passed + " passed, " + failed + " failed, " + (passed + failed) + " total");
        return failed;
    }
}
