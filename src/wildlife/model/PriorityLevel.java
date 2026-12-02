package wildlife.model;

import wildlife.exception.InvalidPriorityException;
/** Priority categories assigned to incidents (Critical is the most urgent). */
public enum PriorityLevel {
    CRITICAL, HIGH, MEDIUM, LOW;
    /**
     * Converts free text into a priority level.
     *
     * @throws InvalidPriorityException if the text is empty or unknown
     */
    public static PriorityLevel parse(String text) throws InvalidPriorityException {
        if (text == null || text.isBlank()) {
            throw new InvalidPriorityException("Priority level must not be empty.");
        }
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidPriorityException(
                    "Unknown priority level '" + text.trim() + "'. Valid: critical, high, medium, low.", e);
        }
    }
    /** @return a capitalised label for display */
    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
