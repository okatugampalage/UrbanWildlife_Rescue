package wildlife.service;

import java.util.List;
import wildlife.model.RescueIncident;

/**
 * The result of searching for teams for one pending incident.
 *
 * @param incident the incident that was searched for
 * @param matches  suitable teams, best first (empty when none qualify)
 */
public record MatchSummary(RescueIncident incident, List<TeamMatch> matches) {
}
