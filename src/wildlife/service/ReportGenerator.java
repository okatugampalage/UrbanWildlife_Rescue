package wildlife.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import wildlife.model.IncidentStatus;
import wildlife.model.PriorityLevel;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
/** Builds the text report of completed, active and pending rescue incidents. */
public class ReportGenerator {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /**
     * @param incidents all incidents
     * @param teams     all teams (used for the team summary)
     * @return the formatted report text
     */
    public String generate(Collection<RescueIncident> incidents, Collection<RescueTeam> teams) {
        List<RescueIncident> sorted = new ArrayList<>(incidents);
        sorted.sort(null);

        StringBuilder sb = new StringBuilder();
        sb.append("==== URBAN WILDLIFE RESCUE REPORT ====\n");
        sb.append("Generated: ").append(LocalDateTime.now().format(STAMP)).append("\n\n");
        sb.append(String.format("Total incidents: %d%n", sorted.size()));
        for (IncidentStatus s : IncidentStatus.values()) {
            sb.append(String.format("  %-20s %d%n", s.getLabel(), count(sorted, s)));
        }
        sb.append("\nBy priority level:\n");
        for (PriorityLevel level : PriorityLevel.values()) {
            long n = sorted.stream().filter(i -> i.getPriorityLevel() == level).count();
            sb.append(String.format("  %-20s %d%n", level.getLabel(), n));
        }

        appendSection(sb, "COMPLETED INCIDENTS", sorted, IncidentStatus.COMPLETED);
        appendSection(sb, "IN PROGRESS", sorted, IncidentStatus.IN_PROGRESS);
        appendSection(sb, "ASSIGNED", sorted, IncidentStatus.ASSIGNED);
        appendSection(sb, "PENDING ASSIGNMENT (highest priority first)", sorted, IncidentStatus.PENDING_ASSIGNMENT);

        sb.append("\n--- TEAM WORKLOAD ---\n");
        for (RescueTeam t : teams) {
            sb.append(String.format("%-5s %-12s workload %d/%d%n", t.getTeamId(),
                    t.getStatus().getLabel(), t.getWorkload(), t.getMaxIncidents()));
        }
        return sb.toString();
    }

    private long count(List<RescueIncident> incidents, IncidentStatus status) {
        return incidents.stream().filter(i -> i.getStatus() == status).count();
    }

    private void appendSection(StringBuilder sb, String title, List<RescueIncident> incidents, IncidentStatus status) {
        sb.append("\n--- ").append(title).append(" ---\n");
        boolean any = false;
        for (RescueIncident i : incidents) {
            if (i.getStatus() == status) {
                any = true;
                String team = i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId();
                sb.append(String.format("%-9s %-8s %-10s %-30s %3d %-9s team %s%n", i.getIncidentId(),
                        i.getAnimal().getCategory().getLabel(), i.getAnimal().getCondition().getLabel(),
                        i.getLocation(), i.getPriorityScore(), i.getPriorityLevel().getLabel(), team));
            }
        }
        if (!any) {
            sb.append("(none)\n");
        }
    }
}
