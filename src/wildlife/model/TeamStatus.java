package wildlife.model;

import wildlife.exception.InvalidTeamException;
/** Availability status of a rescue team. */
public enum TeamStatus {
    AVAILABLE, ASSIGNED, UNAVAILABLE;
    /**
     * Converts free text into a team status.
     *
     * @throws InvalidTeamException if the text is empty or unknown
     */
    public static TeamStatus parse(String text) throws InvalidTeamException {
        if (text == null || text.isBlank()) {
            throw new InvalidTeamException("Team status must not be empty.");
        }
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidTeamException(
                    "Unknown team status '" + text.trim() + "'. Valid: available, assigned, unavailable.", e);
        }
    }
    /** @return a capitalised label for display */
    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
