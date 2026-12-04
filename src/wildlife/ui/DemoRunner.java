package wildlife.ui;

import java.io.PrintStream;
import java.util.List;
import wildlife.model.RescueCoordinator;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.service.BatchResult;
import wildlife.service.ConcurrentProcessor;
import wildlife.service.IncidentManager;
import wildlife.service.MatchSummary;
import wildlife.service.ReportRequest;
import wildlife.service.TeamMatch;

/**
 * Runs the concurrency demonstration required by the brief:
 * (1) processing multiple incoming reports, (2) calculating priorities
 * concurrently and (3) searching for teams for multiple pending incidents,
 * followed by assigning the best teams in priority order.
 */
public class DemoRunner {

    private final IncidentManager manager;
    private final ConcurrentProcessor processor;
    private final PrintStream out;
    private final RescueCoordinator coordinator = new RescueCoordinator("C01", "Demo Coordinator");

    /**
     * @param manager the shared incident manager
     * @param out     where progress is printed
     */
    public DemoRunner(IncidentManager manager, PrintStream out) {
        this.manager = manager;
        this.processor = new ConcurrentProcessor(manager, 4);
        this.out = out;
    }

    /** Executes the four demonstration steps and prints the outcome of each. */
    public void run() {
        out.println("\n=== Concurrency demonstration (4 worker threads) ===");

        List<ReportRequest> batch = sampleBatch();
        out.println("\n[1] Processing " + batch.size() + " incoming reports concurrently...");
        BatchResult<RescueIncident> reports = processor.processReports(batch);
        reports.getActivity().forEach(line -> out.println("    " + line));
        for (RescueIncident incident : reports.getSuccesses()) {
            out.println("    + " + incident);
        }
        reports.getErrors().forEach(error -> out.println("    ! rejected - " + error));
        out.println("    Threads used: " + reports.getThreadsUsed());

        out.println("\n[2] Calculating priorities of all " + manager.getIncidentCount() + " incidents concurrently...");
        BatchResult<RescueIncident> priorities = processor.recalculatePriorities();
        out.println("    Reassessed " + priorities.getSuccesses().size() + " incidents using threads "
                + priorities.getThreadsUsed());

        out.println("\n[3] Searching for teams for all pending incidents concurrently...");
        BatchResult<MatchSummary> searches = processor.findTeamsForPending();
        for (MatchSummary summary : searches.getSuccesses()) {
            RescueIncident incident = summary.incident();
            String best = summary.matches().isEmpty() ? "no suitable team (stays Pending Assignment)"
                    : summary.matches().get(0).toString();
            out.println("    " + incident.getIncidentId() + " [" + incident.getPriorityLevel().getLabel()
                    + "] -> " + best);
        }
        out.println("    Threads used: " + searches.getThreadsUsed());

        out.println("\n[4] Assigning best teams in priority order (Critical first)...");
        for (RescueIncident incident : manager.getPendingIncidents()) {
            try {
                RescueTeam team = manager.assignBestTeam(incident, coordinator).orElse(null);
                if (team == null) {
                    out.println("    " + incident.getIncidentId() + " remains Pending Assignment");
                } else {
                    out.println("    " + incident.getIncidentId() + " [" + incident.getPriorityLevel().getLabel()
                            + "] assigned to " + team.getTeamId());
                }
            } catch (Exception e) {
                out.println("    ! " + incident.getIncidentId() + ": " + e.getMessage());
            }
        }
        out.println("\nDemonstration finished. Assignments made: " + coordinator.getAssignmentLog().size());
    }

    /** Nine reports; three are deliberately invalid to show per-report error handling. */
    private List<ReportRequest> sampleBatch() {
        return List.of(
                new ReportRequest("bird", "injured", "Harbour Road", "2", "yes", "animal carrier;net", "0712345678"),
                new ReportRequest("mammal", "trapped", "Pine Street Storm Drain", "1", "no", "net;gloves",
                        "pine.resident@example.com"),
                new ReportRequest("reptile", "displaced", "Mill Lane Factory Yard", "1", "yes", "snake tongs",
                        "0723456789"),
                new ReportRequest("dragon", "injured", "Castle Hill", "1", "yes", "", "0734567890"),
                new ReportRequest("bird", "abandoned", "", "3", "no", "", "0745678901"),
                new ReportRequest("mammal", "injured", "Cedar Avenue", "3", "yes", "animal carrier", "0756789012"),
                new ReportRequest("bird", "trapped", "City Hall Rooftop", "1", "no", "climbing equipment;ladder",
                        "hall.staff@example.com"),
                new ReportRequest("reptile", "injured", "Dockside Warehouse", "abc", "no", "snake tongs",
                        "0767890123"),
                new ReportRequest("mammal", "displaced", "North Gate Market", "2", "no", "animal carrier",
                        "0778901234"));
    }
}
