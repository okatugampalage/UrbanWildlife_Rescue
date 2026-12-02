package wildlife.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import wildlife.model.Equipment;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.model.TeamStatus;
/**
 * Finds the rescue teams that can deal with an incident. A team is suitable when
 * it handles the animal category, has every required skill and every required
 * piece of equipment, is available and has spare capacity. Suitable teams are
 * ranked so that less busy and better-skilled teams come first.
 */
public class TeamMatcher {

    private static final int BASE_SCORE = 60;
    private static final int LOAD_WEIGHT = 30;
    private static final int EXTRA_SKILL_POINTS = 2;
    private static final int MAX_EXTRA_SKILLS = 5;
    /**
     * Explains why a team cannot take an incident.
     *
     * @return the reason, or an empty Optional if the team is suitable
     */
    public Optional<String> rejectionReason(RescueIncident incident, RescueTeam team) {
        if (team.getStatus() == TeamStatus.UNAVAILABLE) {
            return Optional.of("team is marked unavailable");
        }
        if (!team.canHandle(incident.getAnimal().getCategory())) {
            return Optional.of("does not handle " + incident.getAnimal().getCategory().getLabel().toLowerCase());
        }
        Set<Skill> missingSkills = team.missingSkills(incident.getAnimal().getRequiredSkills());
        if (!missingSkills.isEmpty()) {
            return Optional.of("missing skills " + missingSkills);
        }
        Set<Equipment> missingEquipment = team.missingEquipment(incident.getSpecialRequirements());
        if (!missingEquipment.isEmpty()) {
            return Optional.of("missing equipment " + missingEquipment);
        }
        if (!team.isAvailable()) {
            return Optional.of("at full capacity (" + team.getWorkload() + "/" + team.getMaxIncidents() + ")");
        }
        return Optional.empty();
    }
    /**
     * Returns the suitable teams for an incident, best first.
     *
     * @param incident the incident to staff
     * @param teams    all registered teams
     * @return an empty list when no team qualifies (the incident stays pending)
     */
    public List<TeamMatch> findSuitableTeams(RescueIncident incident, Collection<RescueTeam> teams) {
        List<TeamMatch> matches = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (rejectionReason(incident, team).isEmpty()) {
                matches.add(new TeamMatch(team, suitabilityScore(incident, team)));
            }
        }
        Collections.sort(matches);
        return matches;
    }

    /** Base 60, up to +30 for spare capacity and up to +10 for additional skills. */
    private int suitabilityScore(RescueIncident incident, RescueTeam team) {
        int spareCapacity = (int) Math.round((1.0 - team.getLoadRatio()) * LOAD_WEIGHT);
        int extraSkills = team.getSkills().size() - incident.getAnimal().getRequiredSkills().size();
        int skillBonus = Math.max(0, Math.min(extraSkills, MAX_EXTRA_SKILLS)) * EXTRA_SKILL_POINTS;
        return BASE_SCORE + spareCapacity + skillBonus;
    }
}
