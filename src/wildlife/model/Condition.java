package wildlife.model;

import wildlife.exception.InvalidPriorityException;

/** The reported condition of the animal(s); each condition carries severity points. */
public enum Condition {
    INJURED(30), TRAPPED(25), ABANDONED(20), DISPLACED(10);

    private final int severityPoints;

    Condition(int severityPoints) {
        this.severityPoints = severityPoints;
    }
    /** @return points this condition contributes to the priority score */
    public int getSeverityPoints() {
        return severityPoints;
    }
    /**
     * Converts free text into a condition.
     *
     * @throws InvalidPriorityException if the text is empty or unknown
     */
    public static Condition parse(String text) throws InvalidPriorityException {
        if (text == null || text.isBlank()) {
            throw new InvalidPriorityException("Animal condition must not be empty.");
        }
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidPriorityException(
                    "Unknown condition '" + text.trim() + "'. Valid: injured, trapped, displaced, abandoned.", e);
        }
    }
    /** @return a capitalised label for display */
    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
