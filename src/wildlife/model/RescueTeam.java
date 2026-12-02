package wildlife.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import wildlife.exception.InvalidTeamException;
import wildlife.exception.TeamUnavailableException;
/**
 * A rescue team profile. The team's workload (the active incidents it holds) is
 * kept private and modified only through synchronised methods, so concurrent
 * assignments can never push a team beyond its maximum number of incidents.
 */
public class RescueTeam {

    private static final Pattern ID_PATTERN = Pattern.compile("T\\d{2,3}");
    private static final int MAX_ALLOWED_INCIDENTS = 5;

    private final String teamId;
    private final List<String> members;
    private final Set<AnimalCategory> categories;
    private final Set<Skill> skills;
    private final Set<Equipment> equipment;
    private final int maxIncidents;
    private final Set<String> activeIncidentIds = new LinkedHashSet<>();
    private TeamStatus status;
    /**
     * Creates an available team.
     *
     * @throws InvalidTeamException if any value is invalid
     */
    public RescueTeam(String teamId, List<String> members, Set<AnimalCategory> categories,
                      Set<Skill> skills, Set<Equipment> equipment, int maxIncidents)
            throws InvalidTeamException {
        this(teamId, members, categories, skills, equipment, TeamStatus.AVAILABLE, maxIncidents);
    }
    /**
     * Creates a team with an explicit status (used when loading from CSV).
     *
     * @throws InvalidTeamException if the ID, members, categories, skills,
     *                              status or capacity are invalid
     */
    public RescueTeam(String teamId, List<String> members, Set<AnimalCategory> categories,
                      Set<Skill> skills, Set<Equipment> equipment, TeamStatus status, int maxIncidents)
            throws InvalidTeamException {
        this.teamId = validateId(teamId);
        List<String> cleanMembers = new ArrayList<>();
        if (members != null) {
            for (String m : members) {
                if (m != null && !m.isBlank()) {
                    cleanMembers.add(m.trim());
                }
            }
        }
        if (cleanMembers.isEmpty()) {
            throw new InvalidTeamException("Team " + this.teamId + " must have at least one member.");
        }
        if (categories == null || categories.isEmpty()) {
            throw new InvalidTeamException("Team " + this.teamId + " must handle at least one animal category.");
        }
        if (skills == null || skills.isEmpty()) {
            throw new InvalidTeamException("Team " + this.teamId + " must have at least one rescue skill.");
        }
        if (status == null) {
            throw new InvalidTeamException("Team " + this.teamId + " must have a status.");
        }
        if (maxIncidents < 1 || maxIncidents > MAX_ALLOWED_INCIDENTS) {
            throw new InvalidTeamException("Maximum simultaneous incidents must be between 1 and "
                    + MAX_ALLOWED_INCIDENTS + " (was " + maxIncidents + ").");
        }
        this.members = Collections.unmodifiableList(cleanMembers);
        this.categories = Collections.unmodifiableSet(EnumSet.copyOf(categories));
        this.skills = Collections.unmodifiableSet(EnumSet.copyOf(skills));
        this.equipment = Collections.unmodifiableSet(new LinkedHashSet<>(
                equipment == null ? Set.<Equipment>of() : equipment));
        this.status = status;
        this.maxIncidents = maxIncidents;
    }

    /**
     * Validates and normalises a team ID such as "t07".
     *
     * @return the upper-case ID (e.g. "T07")
     * @throws InvalidTeamException if the format is wrong
     */
    public static String validateId(String teamId) throws InvalidTeamException {
        if (teamId == null || !ID_PATTERN.matcher(teamId.trim().toUpperCase()).matches()) {
            throw new InvalidTeamException("Team ID must be the letter T followed by 2-3 digits (e.g. T07).");
        }
        return teamId.trim().toUpperCase();
    }

    /** @return true if the team handles the given animal category */
    public boolean canHandle(AnimalCategory category) {
        return categories.contains(category);
    }

    /** @return the required skills the team does not have (empty if it has them all) */
    public Set<Skill> missingSkills(Set<Skill> required) {
        Set<Skill> missing = new LinkedHashSet<>(required);
        missing.removeAll(skills);
        return missing;
    }

    /** @return the required equipment the team does not own (empty if it has it all) */
    public Set<Equipment> missingEquipment(Set<Equipment> required) {
        Set<Equipment> missing = new LinkedHashSet<>(required);
        missing.removeAll(equipment);
        return missing;
    }

    /** @return true if the team is marked available and has spare capacity */
    public synchronized boolean isAvailable() {
        return status == TeamStatus.AVAILABLE && activeIncidentIds.size() < maxIncidents;
    }

    /**
     * Gives the team an incident. The check and the update are one atomic step.
     *
     * @throws TeamUnavailableException if the team is unavailable or at capacity
     */
    public synchronized void assignIncident(String incidentId) throws TeamUnavailableException {
        if (!isAvailable()) {
            throw new TeamUnavailableException("Team " + teamId + " is not available (status "
                    + status.getLabel() + ", workload " + activeIncidentIds.size() + "/" + maxIncidents + ").");
        }
        activeIncidentIds.add(incidentId);
        refreshStatus();
    }

    /** Restores an active incident while loading data (no capacity check). */
    public synchronized void restoreIncident(String incidentId) {
        activeIncidentIds.add(incidentId);
        refreshStatus();
    }

    /** Removes a finished incident from the workload and frees capacity. */
    public synchronized void releaseIncident(String incidentId) {
        activeIncidentIds.remove(incidentId);
        refreshStatus();
    }

    /**
     * Marks the team on or off duty.
     *
     * @param unavailable true to mark the team unavailable, false to return it to duty
     */
    public synchronized void setUnavailable(boolean unavailable) {
        if (unavailable) {
            status = TeamStatus.UNAVAILABLE;
        } else if (status == TeamStatus.UNAVAILABLE) {
            status = TeamStatus.AVAILABLE;
        }
        refreshStatus();
    }

    /** Keeps AVAILABLE/ASSIGNED consistent with the current workload. */
    private void refreshStatus() {
        if (status == TeamStatus.AVAILABLE && activeIncidentIds.size() >= maxIncidents) {
            status = TeamStatus.ASSIGNED;
        } else if (status == TeamStatus.ASSIGNED && activeIncidentIds.size() < maxIncidents) {
            status = TeamStatus.AVAILABLE;
        }
    }

    /** @return workload as a fraction of capacity (0.0 - 1.0) */
    public synchronized double getLoadRatio() {
        return (double) activeIncidentIds.size() / maxIncidents;
    }

    public synchronized int getWorkload() {
        return activeIncidentIds.size();
    }

    public synchronized TeamStatus getStatus() {
        return status;
    }

    public String getTeamId() {
        return teamId;
    }

    public List<String> getMembers() {
        return members;
    }

    public Set<AnimalCategory> getCategories() {
        return categories;
    }

    public Set<Skill> getSkills() {
        return skills;
    }

    public Set<Equipment> getEquipment() {
        return equipment;
    }

    public int getMaxIncidents() {
        return maxIncidents;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof RescueTeam && teamId.equals(((RescueTeam) o).teamId);
    }

    @Override
    public int hashCode() {
        return teamId.hashCode();
    }

    @Override
    public String toString() {
        return teamId + " [" + getStatus().getLabel() + ", workload " + getWorkload() + "/" + maxIncidents + "]";
    }
}
