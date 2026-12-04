package wildlife;

import static wildlife.TestSupport.assertEquals;
import static wildlife.TestSupport.assertTrue;
import static wildlife.TestSupport.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import wildlife.exception.TeamUnavailableException;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.service.BatchResult;
import wildlife.service.ConcurrentProcessor;
import wildlife.service.IncidentManager;
import wildlife.service.MatchSummary;
import wildlife.service.ReportRequest;
/** Concurrency tests: unique IDs, no over-booking of teams, and batch processing. */
final class ConcurrencyTests {

    private ConcurrencyTests() {
    }

    static void run() {
        test("TC-28", "100 reports on 8 threads give 100 unique IDs and no lost incidents", () -> {
            IncidentManager m = new IncidentManager();
            ConcurrentProcessor processor = new ConcurrentProcessor(m, 8);
            List<ReportRequest> requests = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                requests.add(TestData.request("bird", "injured", "Elm Street " + i, "1", "no", ""));
            }
            BatchResult<RescueIncident> result = processor.processReports(requests);
            Set<String> ids = new HashSet<>();
            result.getSuccesses().forEach(i -> ids.add(i.getIncidentId()));
            assertEquals(100, result.getSuccesses().size(), "successful reports");
            assertEquals(100, ids.size(), "unique IDs");
            assertEquals(100, m.getIncidentCount(), "stored incidents");
            assertTrue(result.getErrors().isEmpty(), "no errors expected");
        });

        test("TC-29", "10 threads racing for a team with capacity 2: exactly 2 succeed", () -> {
            IncidentManager m = new IncidentManager();
            RescueTeam team = TestData.birdTeam("T01", 2);
            m.registerTeam(team);
            List<String> ids = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                ids.add(m.reportIncident(TestData.request("bird", "injured", "Elm Street " + i, "1", "no", "")).getIncidentId());
            }
            AtomicInteger succeeded = new AtomicInteger();
            AtomicInteger refused = new AtomicInteger();
            ExecutorService pool = Executors.newFixedThreadPool(10);
            List<Future<?>> futures = new ArrayList<>();
            for (String id : ids) {
                Callable<Void> task = () -> {
                    try {
                        m.assignTeam(id, "T01", null);
                        succeeded.incrementAndGet();
                    } catch (TeamUnavailableException e) {
                        refused.incrementAndGet();
                    }
                    return null;
                };
                futures.add(pool.submit(task));
            }
            for (Future<?> f : futures) {
                f.get();
            }
            pool.shutdown();
            assertEquals(2, succeeded.get(), "successful assignments");
            assertEquals(8, refused.get(), "refused assignments");
            assertEquals(2, team.getWorkload(), "team workload");
        });

        test("TC-30", "Concurrent priority recalculation and team search process every incident", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 3));
            for (int i = 0; i < 40; i++) {
                m.reportIncident(TestData.request("bird", "injured", "Elm Street " + i, "2", "yes", ""));
            }
            ConcurrentProcessor processor = new ConcurrentProcessor(m, 4);
            BatchResult<RescueIncident> priorities = processor.recalculatePriorities();
            BatchResult<MatchSummary> searches = processor.findTeamsForPending();
            assertEquals(40, priorities.getSuccesses().size(), "reassessed incidents");
            assertEquals(40, searches.getSuccesses().size(), "searched incidents");
            assertTrue(searches.getSuccesses().stream().allMatch(s -> s.matches().size() == 1), "each finds T01");
            assertTrue(!priorities.getThreadsUsed().isEmpty(), "worker threads recorded");
        });

        test("TC-31", "Invalid reports in a batch are collected and do not stop valid ones", () -> {
            IncidentManager m = new IncidentManager();
            ConcurrentProcessor processor = new ConcurrentProcessor(m, 3);
            List<ReportRequest> requests = List.of(
                    TestData.request("bird", "injured", "Elm Street", "1", "no", ""),
                    TestData.request("dragon", "injured", "Elm Street", "1", "no", ""),
                    TestData.request("bird", "injured", "", "1", "no", ""),
                    TestData.request("mammal", "trapped", "Canal Footbridge", "1", "yes", ""));
            BatchResult<RescueIncident> result = processor.processReports(requests);
            assertEquals(2, result.getSuccesses().size(), "valid reports");
            assertEquals(2, result.getErrors().size(), "rejected reports");
        });
    }
}
