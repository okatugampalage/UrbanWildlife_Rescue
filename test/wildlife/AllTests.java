package wildlife;
/** Runs every automated test and exits with a non-zero code if any test fails. */
public final class AllTests {

    private AllTests() {
    }

    public static void main(String[] args) {
        System.out.println("=== Priority and team-matching tests ===");
        PriorityAndMatchingTests.run();
        System.out.println("\n=== Manager, validation and exception tests ===");
        ManagerTests.run();
        System.out.println("\n=== File handling tests ===");
        FileTests.run();
        System.out.println("\n=== Concurrency tests ===");
        ConcurrencyTests.run();
        int failures = TestSupport.summary();
        System.exit(failures == 0 ? 0 : 1);
    }
}
