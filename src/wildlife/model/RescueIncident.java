package wildlife.model;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import wildlife.exception.InvalidPriorityException;
import wildlife.exception.InvalidStatusTransitionException;
import wildlife.exception.MissingLocationException;

/**
 * A reported rescue incident. Immutable report data (animal, location, danger,
 * requirements, contact) is separated from mutable state (priority, status,
 * assigned team); the mutable state is guarded by synchronised methods so that
 * several threads can work on different incidents safely.
 */
public class RescueIncident implements Comparable<RescueIncident> {

    private final String incidentId;
    private final Animal animal;
    private final String location;
    private final boolean immediateDanger;
    private final Set<Equipment> specialRequirements;
    private final String reporterContact;
    private final LocalDateTime reportedAt;

    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private String assignedTeamId;

    /**
     * Creates a brand new incident: pending, with a provisional priority of LOW (0)
     * until the {@code PriorityCalculator} has assessed it.
     *
     * @throws MissingLocationException if the location is blank
     */
    public RescueIncident(String incidentId, Animal animal, String location, boolean immediateDanger,
                          Set<Equipment> specialRequirements, String reporterContact)
            throws MissingLocationException {
        this(incidentId, animal, location, immediateDanger, specialRequirements, reporterContact,
                0, PriorityLevel.LOW, IncidentStatus.PENDING_ASSIGNMENT, null, LocalDateTime.now());
    }

    /**
     * Full constructor used when an incident is restored from a CSV file.
     *
     * @throws MissingLocationException if the location is blank
     */
    public RescueIncident(String incidentId, Animal animal, String location, boolean immediateDanger,
                          Set<Equipment> specialRequirements, String reporterContact,
                          int priorityScore, PriorityLevel priorityLevel, IncidentStatus status,
                          String assignedTeamId, LocalDateTime reportedAt) throws MissingLocationException {
        if (incidentId == null || incidentId.isBlank()) {
            throw new IllegalArgumentException("Incident ID must not be empty.");
        }
        if (animal == null || priorityLevel == null || status == null) {
            throw new IllegalArgumentException("Animal, priority level and status must not be null.");
        }
        this.incidentId = incidentId.trim().toUpperCase();
        this.animal = animal;
        this.location = validateLocation(location);
        this.immediateDanger = immediateDanger;
        this.specialRequirements = Collections.unmodifiableSet(new LinkedHashSet<>(
                specialRequirements == null ? Set.<Equipment>of() : specialRequirements));
        this.reporterContact = reporterContact == null ? "" : reporterContact.trim();
        this.priorityScore = priorityScore;
        this.priorityLevel = priorityLevel;
        this.status = status;
        this.assignedTeamId = assignedTeamId;
        this.reportedAt = (reportedAt == null ? LocalDateTime.now() : reportedAt).truncatedTo(ChronoUnit.SECONDS);
    }

    /**
     * Validates and trims a location string.
     *
     * @return the trimmed location
     * @throws MissingLocationException if the location is null, blank or a placeholder such as "unknown"
     */
    public static String validateLocation(String location) throws MissingLocationException {
        if (location == null || location.isBlank()) {
            throw new MissingLocationException("A location is required to dispatch a rescue team.");
        }
        String trimmed = location.trim();
        if (trimmed.equalsIgnoreCase("unknown") || trimmed.equalsIgnoreCase("n/a") || trimmed.length() < 3) {
            throw new MissingLocationException("Location '" + trimmed + "' is not specific enough.");
        }
        return trimmed;
    }
    /**
     * Stores the calculated priority.
     *
     * @throws InvalidPriorityException if the score is outside 0-100 or the level is null
     */
    public synchronized void setPriority(int score, PriorityLevel level) throws InvalidPriorityException {
        if (score < 0 || score > 100) {
            throw new InvalidPriorityException("Priority score must be between 0 and 100 but was " + score + ".");
        }
        if (level == null) {
            throw new InvalidPriorityException("Priority level must not be null.");
        }
        this.priorityScore = score;
        this.priorityLevel = level;
    }
    /**
     * Marks the incident as assigned to a team.
     *
     * @throws InvalidStatusTransitionException if the incident is not pending assignment
     */
    public synchronized void assignToTeam(String teamId) throws InvalidStatusTransitionException {
        if (!status.canTransitionTo(IncidentStatus.ASSIGNED)) {
            throw new InvalidStatusTransitionException(
                    "Incident " + incidentId + " is " + status.getLabel() + " and cannot be assigned.");
        }
        this.assignedTeamId = teamId;
        this.status = IncidentStatus.ASSIGNED;
    }

    /**
     * Moves the incident to a new status if the life-cycle allows it.
     *
     * @throws InvalidStatusTransitionException if the transition is not permitted
     */
    public synchronized void changeStatus(IncidentStatus next) throws InvalidStatusTransitionException {
        if (next == null || !status.canTransitionTo(next)) {
            throw new InvalidStatusTransitionException("Cannot change " + incidentId + " from "
                    + status.getLabel() + " to " + (next == null ? "null" : next.getLabel()) + ".");
        }
        this.status = next;
    }

    /** Recovery operation: removes an invalid assignment found while loading data. */
    public synchronized void releaseAssignment() {
        this.status = IncidentStatus.PENDING_ASSIGNMENT;
        this.assignedTeamId = null;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public String getLocation() {
        return location;
    }

    public boolean hasImmediateDanger() {
        return immediateDanger;
    }

    public Set<Equipment> getSpecialRequirements() {
        return specialRequirements;
    }

    public String getReporterContact() {
        return reporterContact;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public synchronized int getPriorityScore() {
        return priorityScore;
    }

    public synchronized PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public synchronized IncidentStatus getStatus() {
        return status;
    }

    public synchronized String getAssignedTeamId() {
        return assignedTeamId;
    }

    /** @return true while the incident still needs a team */
    public boolean isPending() {
        return getStatus() == IncidentStatus.PENDING_ASSIGNMENT;
    }

    /**
     * Natural ordering: highest priority score first, then earliest report,
     * then ID. Sorting a list of incidents therefore puts Critical cases first.
     */
    @Override
    public int compareTo(RescueIncident other) {
        int byScore = Integer.compare(other.getPriorityScore(), this.getPriorityScore());
        if (byScore != 0) {
            return byScore;
        }
        int byTime = this.reportedAt.compareTo(other.reportedAt);
        return byTime != 0 ? byTime : this.incidentId.compareTo(other.incidentId);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof RescueIncident && incidentId.equals(((RescueIncident) o).incidentId);
    }

    @Override
    public int hashCode() {
        return incidentId.hashCode();
    }

    @Override
    public String toString() {
        return incidentId + " [" + animal + ", " + location + ", " + getPriorityLevel().getLabel()
                + " (" + getPriorityScore() + "), " + getStatus().getLabel() + "]";
    }
}
