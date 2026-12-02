package wildlife.service;

import wildlife.model.RescueTeam;
/** A suitable team together with its suitability score (higher is better). */
public class TeamMatch implements Comparable<TeamMatch> {

    private final RescueTeam team;
    private final int score;

    public TeamMatch(RescueTeam team, int score) {
        this.team = team;
        this.score = score;
    }

    public RescueTeam getTeam() {
        return team;
    }

    public int getScore() {
        return score;
    }
    /** Best match first; ties are broken by team ID so ordering is deterministic. */
    @Override
    public int compareTo(TeamMatch other) {
        int bySuitability = Integer.compare(other.score, this.score);
        return bySuitability != 0 ? bySuitability : team.getTeamId().compareTo(other.team.getTeamId());
    }

    @Override
    public String toString() {
        return team.getTeamId() + " (suitability " + score + ", workload " + team.getWorkload()
                + "/" + team.getMaxIncidents() + ")";
    }
}
