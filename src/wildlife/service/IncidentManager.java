package wildlife.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import wildlife.exception.DuplicateIncidentException;
import wildlife.exception.InvalidStatusTransitionException;
import wildlife.exception.InvalidTeamException;
import wildlife.exception.MissingEquipmentException;
import wildlife.exception.RecordNotFoundException;
import wildlife.exception.TeamUnavailableException;
import wildlife.exception.WildlifeException;
import wildlife.model.Animal;
import wildlife.model.AnimalCategory;
import wildlife.model.Condition;
import wildlife.model.Equipment;
import wildlife.model.IncidentStatus;
import wildlife.model.RescueCoordinator;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.util.AppLogger;
import wildlife.util.InputParser;
/**
 * Central service of the system: it stores incidents and teams, validates
 * reports, calculates priorities, delegates matching and enforces the
 * assignment rules. Collections are concurrent and the operations that change
 * several objects at once are synchronised, so the manager is thread-safe.
 */
public class IncidentManager {

    private static final Logger LOG = AppLogger.get(IncidentManager.class);

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final Map<String, RescueTeam> teams = new ConcurrentHashMap<>();
    private final AtomicInteger idCounter = new AtomicInteger(0);
    private final PriorityCalculator priorityCalculator = new PriorityCalculator();
    private final TeamMatcher teamMatcher = new TeamMatcher();
    private final ReportGenerator reportGenerator = new ReportGenerator();

    // Incident reporting
    /**
     * Validates a report, creates an incident with a unique ID, calculates its
     * priority and stores it. The incident starts in Pending Assignment.
     *
     * @param request the raw report data
     * @return the new incident
     * @throws WildlifeException if any field is invalid
     */
    public RescueIncident reportIncident(ReportRequest request) throws WildlifeException {
        AnimalCategory category = AnimalCategory.parse(request.animalType());
        Condition condition = Condition.parse(request.condition());
        int count = InputParser.parsePositiveInt(request.animalCount(), "Number of animals");
        boolean danger = InputParser.parseYesNo(request.immediateDanger());
        String location = RescueIncident.validateLocation(request.location());
        String contact = InputParser.validateContact(request.reporterContact());
        Set<Equipment> requirements = Equipment.parseSet(request.specialRequirements());

        String id;
        do {
            id = String.format("INC-%04d", idCounter.incrementAndGet());
        } while (incidents.containsKey(id));

        RescueIncident incident = new RescueIncident(id, Animal.create(category, condition, count),
                location, danger, requirements, contact);
        priorityCalculator.assess(incident);
        if (incidents.putIfAbsent(id, incident) != null) {
            throw new DuplicateIncidentException("Incident ID " + id + " already exists.");
        }
        LOG.info("Reported " + incident);
        return incident;
    }

    /**
     * Adds an existing incident (for example loaded from a file).
     *
     * @throws DuplicateIncidentException if the ID is already in use
     */
    public void addIncident(RescueIncident incident) throws DuplicateIncidentException {
        if (incidents.putIfAbsent(incident.getIncidentId(), incident) != null) {
            throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId() + ".");
        }
        String digits = incident.getIncidentId().replaceAll("\\D", "");
        if (!digits.isEmpty()) {
            idCounter.accumulateAndGet(Integer.parseInt(digits), Math::max);
        }
    }

    /** Recalculates the priority of an incident (used by the concurrent processor). */
    public RescueIncident reassessPriority(RescueIncident incident) throws WildlifeException {
        priorityCalculator.assess(incident);
        return incident;
    }

    /** @return text describing how an incident's score was built up */
    public String explainPriority(RescueIncident incident) {
        return priorityCalculator.explain(incident);
    }

    // Team management
    /**
     * Registers a rescue team.
     *
     * @throws InvalidTeamException if a team with the same ID exists
     */
    public void registerTeam(RescueTeam team) throws InvalidTeamException {
        if (teams.putIfAbsent(team.getTeamId(), team) != null) {
            throw new InvalidTeamException("Team ID " + team.getTeamId() + " is already registered.");
        }
        LOG.info("Registered team " + team);
    }

    /** @return true if a team with the ID exists */
    public boolean hasTeam(String teamId) {
        return teamId != null && teams.containsKey(teamId.trim().toUpperCase());
    }

    /**
     * Switches a team on or off duty.
     *
     * @throws RecordNotFoundException  if the team does not exist
     * @throws TeamUnavailableException if trying to mark a full team available
     */
    public synchronized void setTeamAvailability(String teamId, boolean available) throws WildlifeException {
        RescueTeam team = getTeam(teamId);
        if (available && team.getWorkload() >= team.getMaxIncidents()) {
            throw new TeamUnavailableException("Team " + team.getTeamId()
                    + " cannot be set to Available while at full capacity ("
                    + team.getWorkload() + "/" + team.getMaxIncidents()
                    + "). Complete an active incident first.");
        }
        if (!available && team.getWorkload() > 0) {
            throw new TeamUnavailableException("Team " + team.getTeamId()
                    + " cannot be marked Unavailable while it has "
                    + team.getWorkload() + " active incident(s). Complete them first.");
        }
        team.setUnavailable(!available);
        LOG.info("Team " + team.getTeamId() + (available ? " returned to duty" : " marked unavailable"));
    }

    /**
     * After incidents and teams are loaded, rebuilds each team's workload from
     * the active incidents and clears assignments that point to unknown teams.
     *
     * @return warnings describing anything that had to be corrected
     */
    public List<String> reconcileAssignments() {
        List<String> warnings = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            if (!incident.getStatus().isActive()) {
                continue;
            }
            RescueTeam team = teams.get(incident.getAssignedTeamId());
            if (team == null) {
                warnings.add(incident.getIncidentId() + " referenced unknown team "
                        + incident.getAssignedTeamId() + "; reset to Pending Assignment.");
                incident.releaseAssignment();
            } else {
                team.restoreIncident(incident.getIncidentId());
            }
        }
        warnings.forEach(LOG::warning);
        return warnings;
    }

    // Team matching and assignment

    /**
     * Finds suitable teams for an incident, best match first.
     *
     * @throws RecordNotFoundException if the incident does not exist
     */
    public List<TeamMatch> findTeamsFor(String incidentId) throws RecordNotFoundException {
        return findTeamsFor(getIncident(incidentId));
    }

    /** @return suitable teams for the given incident, best match first (may be empty) */
    public List<TeamMatch> findTeamsFor(RescueIncident incident) {
        return teamMatcher.findSuitableTeams(incident, teams.values());
    }

    /** @return each team ID mapped to the reason it cannot take the incident (suitable teams omitted) */
    public Map<String, String> explainRejections(RescueIncident incident) {
        Map<String, String> reasons = new TreeMap<>();
        for (RescueTeam team : teams.values()) {
            Optional<String> reason = teamMatcher.rejectionReason(incident, team);
            reason.ifPresent(r -> reasons.put(team.getTeamId(), r));
        }
        return reasons;
    }
    /**
     * Assigns a team to a pending incident. The whole check-and-update sequence is
     * atomic, so two coordinators (or threads) can never over-book a team.
     *
     * @param incidentId  the incident to staff
     * @param teamId      the chosen team
     * @param coordinator the coordinator making the assignment (may be null)
     * @throws TeamUnavailableException         if the team is unavailable or full
     * @throws MissingEquipmentException        if the team lacks required equipment
     * @throws InvalidTeamException             if the team cannot handle the animal or lacks skills
     * @throws InvalidStatusTransitionException if the incident is not pending
     * @throws RecordNotFoundException          if the incident or team does not exist
     */
    public synchronized void assignTeam(String incidentId, String teamId, RescueCoordinator coordinator)
            throws WildlifeException {
        RescueIncident incident = getIncident(incidentId);
        RescueTeam team = getTeam(teamId);

        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId() + " is already "
                    + incident.getStatus().getLabel() + " and cannot be assigned again.");
        }
        if (!team.isAvailable()) {
            throw new TeamUnavailableException("Team " + team.getTeamId() + " is not available (status "
                    + team.getStatus().getLabel() + ", workload " + team.getWorkload() + "/"
                    + team.getMaxIncidents() + ").");
        }
        if (!team.canHandle(incident.getAnimal().getCategory())) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " does not handle "
                    + incident.getAnimal().getCategory().getLabel().toLowerCase() + " incidents.");
        }
        Set<Skill> missingSkills = team.missingSkills(incident.getAnimal().getRequiredSkills());
        if (!missingSkills.isEmpty()) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " lacks required skills " + missingSkills + ".");
        }
        Set<Equipment> missing = team.missingEquipment(incident.getSpecialRequirements());
        if (!missing.isEmpty()) {
            throw new MissingEquipmentException("Team " + team.getTeamId() + " lacks required equipment: "
                    + Equipment.join(missing, ", ") + ".");
        }

        team.assignIncident(incident.getIncidentId());
        incident.assignToTeam(team.getTeamId());
        if (coordinator != null) {
            coordinator.recordAssignment(incident.getIncidentId(), team.getTeamId());
        }
        LOG.info("Assigned " + incident.getIncidentId() + " to " + team.getTeamId());
    }

    /**
     * Assigns the best matching team, if any. When no team is suitable the
     * incident simply stays in Pending Assignment.
     *
     * @return the assigned team, or empty if the incident remains pending
     */
    public Optional<RescueTeam> assignBestTeam(RescueIncident incident, RescueCoordinator coordinator)
            throws WildlifeException {
        for (TeamMatch match : findTeamsFor(incident)) {
            try {
                assignTeam(incident.getIncidentId(), match.getTeam().getTeamId(), coordinator);
                return Optional.of(match.getTeam());
            } catch (TeamUnavailableException e) {
                LOG.fine("Team filled while assigning, trying next: " + e.getMessage());
            }
        }
        return Optional.empty();
    }

    /**
     * Updates the status of an incident (In Progress or Completed). Completing an
     * incident releases the team's capacity.
     *
     * @throws InvalidStatusTransitionException if the change is not allowed
     * @throws RecordNotFoundException          if the incident does not exist
     */
    public synchronized void updateStatus(String incidentId, IncidentStatus next) throws WildlifeException {
        RescueIncident incident = getIncident(incidentId);
        if (next == IncidentStatus.PENDING_ASSIGNMENT || next == IncidentStatus.ASSIGNED) {
            throw new InvalidStatusTransitionException(
                    "'" + next.getLabel() + "' can only be set by assigning a team.");
        }
        incident.changeStatus(next);
        if (next == IncidentStatus.COMPLETED && incident.getAssignedTeamId() != null) {
            RescueTeam team = teams.get(incident.getAssignedTeamId());
            if (team != null) {
                team.releaseIncident(incident.getIncidentId());
            }
        }
        LOG.info("Status of " + incident.getIncidentId() + " changed to " + next.getLabel());
    }

    // Query methods

    /**
     * @throws RecordNotFoundException if no incident has the ID
     */
    public RescueIncident getIncident(String incidentId) throws RecordNotFoundException {
        RescueIncident incident = incidentId == null ? null : incidents.get(incidentId.trim().toUpperCase());
        if (incident == null) {
            throw new RecordNotFoundException("No incident found with ID '" + incidentId + "'.");
        }
        return incident;
    }

    /**
     * @throws RecordNotFoundException if no team has the ID
     */
    public RescueTeam getTeam(String teamId) throws RecordNotFoundException {
        RescueTeam team = teamId == null ? null : teams.get(teamId.trim().toUpperCase());
        if (team == null) {
            throw new RecordNotFoundException("No team found with ID '" + teamId + "'.");
        }
        return team;
    }

    /** @return all incidents, highest priority first */
    public List<RescueIncident> getIncidentsByPriority() {
        List<RescueIncident> list = new ArrayList<>(incidents.values());
        list.sort(null);
        return list;
    }

    /** @return incidents waiting for a team, highest priority first */
    public List<RescueIncident> getPendingIncidents() {
        List<RescueIncident> list = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            if (incident.isPending()) {
                list.add(incident);
            }
        }
        list.sort(null);
        return list;
    }

    /** @return all teams ordered by ID */
    public List<RescueTeam> getTeams() {
        List<RescueTeam> list = new ArrayList<>(teams.values());
        list.sort((a, b) -> a.getTeamId().compareTo(b.getTeamId()));
        return list;
    }

    /** @return number of stored incidents */
    public int getIncidentCount() {
        return incidents.size();
    }

    /** @return the formatted report of completed and pending incidents */
    public String generateReport() {
        return reportGenerator.generate(getIncidentsByPriority(), getTeams());
    }

    /** @return an unmodifiable view of all incidents (for persistence) */
    public Collection<RescueIncident> getAllIncidents() {
        return getIncidentsByPriority();
    }
}
