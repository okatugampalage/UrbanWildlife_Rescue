package wildlife.service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import wildlife.model.RescueIncident;
/**
 * Demonstrates concurrent processing with a fixed thread pool. It supports the
 * three concurrent activities of the brief: processing several incoming
 * reports, calculating priorities, and searching for teams for several pending
 * incidents. All shared state lives in the thread-safe {@link IncidentManager}.
 */
public class ConcurrentProcessor {

    private final IncidentManager manager;
    private final int threadCount;

    /**
     * @param manager     the shared incident manager
     * @param threadCount number of worker threads (at least 1)
     */
    public ConcurrentProcessor(IncidentManager manager, int threadCount) {
        if (threadCount < 1) {
            throw new IllegalArgumentException("At least one worker thread is required.");
        }
        this.manager = manager;
        this.threadCount = threadCount;
    }
    /**
     * Processes many incoming reports in parallel. Invalid reports are collected
     * as errors and do not stop the other reports.
     */
    public BatchResult<RescueIncident> processReports(List<ReportRequest> requests) {
        BatchResult<RescueIncident> result = new BatchResult<>();
        List<Callable<RescueIncident>> tasks = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            final int number = i + 1;
            final ReportRequest request = requests.get(i);
            tasks.add(() -> {
                result.recordThread();
                result.log("Report " + number + " handled by " + Thread.currentThread().getName());
                return manager.reportIncident(request);
            });
        }
        runAll(tasks, result, "Report ");
        return result;
    }
    /** Recalculates the priority of every stored incident in parallel. */
    public BatchResult<RescueIncident> recalculatePriorities() {
        BatchResult<RescueIncident> result = new BatchResult<>();
        List<Callable<RescueIncident>> tasks = new ArrayList<>();
        for (RescueIncident incident : manager.getAllIncidents()) {
            tasks.add(() -> {
                result.recordThread();
                result.log(incident.getIncidentId() + " assessed by " + Thread.currentThread().getName());
                return manager.reassessPriority(incident);
            });
        }
        runAll(tasks, result, "Incident ");
        return result;
    }

    /** Searches for suitable teams for every pending incident in parallel. */
    public BatchResult<MatchSummary> findTeamsForPending() {
        BatchResult<MatchSummary> result = new BatchResult<>();
        List<Callable<MatchSummary>> tasks = new ArrayList<>();
        for (RescueIncident incident : manager.getPendingIncidents()) {
            tasks.add(() -> {
                result.recordThread();
                result.log(incident.getIncidentId() + " searched by " + Thread.currentThread().getName());
                return new MatchSummary(incident, manager.findTeamsFor(incident));
            });
        }
        runAll(tasks, result, "Search ");
        return result;
    }
    /**
     * Runs the tasks on a fixed pool and collects results in task order.
     * A failed task becomes an error message instead of aborting the batch.
     */
    private <T> void runAll(List<Callable<T>> tasks, BatchResult<T> result, String label) {
        AtomicInteger threadNumber = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threadCount,
                runnable -> new Thread(runnable, "rescue-worker-" + threadNumber.incrementAndGet()));
        try {
            List<Future<T>> futures = pool.invokeAll(tasks);
            for (int i = 0; i < futures.size(); i++) {
                try {
                    result.addSuccess(futures.get(i).get());
                } catch (ExecutionException e) {
                    result.addError(label + (i + 1) + ": " + e.getCause().getMessage());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            result.addError("Batch interrupted before completion.");
        } finally {
            pool.shutdown();
            try {
                if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
                    pool.shutdownNow();
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
