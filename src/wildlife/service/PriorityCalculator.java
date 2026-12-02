package wildlife.service;

import java.util.List;
import java.util.Locale;
import wildlife.exception.InvalidPriorityException;
import wildlife.model.Animal;
import wildlife.model.PriorityLevel;
import wildlife.model.RescueIncident;
/**
 * Calculates the priority score (0-100) of an incident and classifies it as
 * Critical, High, Medium or Low. The class holds no mutable state, so one
 * instance can be shared by many threads.
 *
 * <p>Score = condition points (10-30) + immediate danger (30) +
 * number-of-animals points (0-20) + location risk (0-15).</p>
 */
public class PriorityCalculator {

    /** Minimum score for each level. */
    public static final int CRITICAL_THRESHOLD = 70;
    public static final int HIGH_THRESHOLD = 50;
    public static final int MEDIUM_THRESHOLD = 30;

    private static final int DANGER_POINTS = 30;
    private static final int HIGH_RISK_POINTS = 15;
    private static final int MEDIUM_RISK_POINTS = 8;

    private static final List<String> HIGH_RISK_AREAS = List.of(
            "highway", "motorway", "road", "junction", "railway", "river", "canal",
            "rooftop", "drain", "bridge", "construction", "flyover");
    private static final List<String> MEDIUM_RISK_AREAS = List.of(
            "market", "school", "station", "parking", "industrial", "factory", "mall");

    /** @return the priority score of an incident */
    public int calculateScore(RescueIncident incident) {
        return calculateScore(incident.getAnimal(), incident.hasImmediateDanger(), incident.getLocation());
    }

    /**
     * Overloaded variant that works from the raw factors.
     *
     * @param animal  the animal group (condition and count)
     * @param danger  whether there is immediate danger
     * @param location the incident location
     * @return score capped to the range 0-100
     */
    public int calculateScore(Animal animal, boolean danger, String location) {
        int score = animal.getCondition().getSeverityPoints()
                + (danger ? DANGER_POINTS : 0)
                + countPoints(animal.getCount())
                + locationRisk(location);
        return Math.min(100, score);
    }

    /** @return points for the number of animals: 1 -> 0, 2 -> 6, 3-4 -> 12, 5 or more -> 20 */
    public int countPoints(int count) {
        if (count >= 5) {
            return 20;
        }
        if (count >= 3) {
            return 12;
        }
        return count == 2 ? 6 : 0;
    }

    /** @return environmental risk points (15 high-risk area, 8 busy area, 0 otherwise) */
    public int locationRisk(String location) {
        String text = location == null ? "" : location.toLowerCase(Locale.ROOT);
        for (String keyword : HIGH_RISK_AREAS) {
            if (text.contains(keyword)) {
                return HIGH_RISK_POINTS;
            }
        }
        for (String keyword : MEDIUM_RISK_AREAS) {
            if (text.contains(keyword)) {
                return MEDIUM_RISK_POINTS;
            }
        }
        return 0;
    }
    /** @return the level for a score (70+ Critical, 50+ High, 30+ Medium, otherwise Low) */
    public static PriorityLevel classify(int score) {
        if (score >= CRITICAL_THRESHOLD) {
            return PriorityLevel.CRITICAL;
        }
        if (score >= HIGH_THRESHOLD) {
            return PriorityLevel.HIGH;
        }
        return score >= MEDIUM_THRESHOLD ? PriorityLevel.MEDIUM : PriorityLevel.LOW;
    }
    /**
     * Calculates and stores the priority of an incident.
     *
     * @throws InvalidPriorityException if the calculated score is invalid
     */
    public void assess(RescueIncident incident) throws InvalidPriorityException {
        int score = calculateScore(incident);
        incident.setPriority(score, classify(score));
    }
    /** @return a one-line explanation of how the score was built up */
    public String explain(RescueIncident incident) {
        int condition = incident.getAnimal().getCondition().getSeverityPoints();
        int danger = incident.hasImmediateDanger() ? DANGER_POINTS : 0;
        int count = countPoints(incident.getAnimal().getCount());
        int location = locationRisk(incident.getLocation());
        return String.format("condition %d + danger %d + animals %d + location %d = %d",
                condition, danger, count, location, calculateScore(incident));
    }
}
