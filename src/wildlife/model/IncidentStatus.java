package wildlife.model;

import wildlife.exception.InvalidInputException;

/** Life-cycle states of a rescue incident together with the allowed transitions. */
public enum IncidentStatus {
    PENDING_ASSIGNMENT("Pending Assignment"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    private final String label;

    IncidentStatus(String label) {
        this.label = label;
    }
    /** @return the display label, e.g. "Pending Assignment" */
    public String getLabel() {
        return label;
    }
    /**
     * Checks whether the life-cycle allows moving from this status to another.
     *
     * @param next the requested status
     * @return true if the transition is permitted
     */
    public boolean canTransitionTo(IncidentStatus next) {
        return switch (this) {
            case PENDING_ASSIGNMENT -> next == ASSIGNED;
            case ASSIGNED -> next == IN_PROGRESS;
            case IN_PROGRESS -> next == COMPLETED;
            case COMPLETED -> false;
        };
    }
    /** @return true while a team is working on, or committed to, the incident */
    public boolean isActive() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }
    /**
     * Converts free text such as "in progress" or "PENDING" into a status.
     *
     * @throws InvalidInputException if the text is not recognised
     */
    public static IncidentStatus parse(String text) throws InvalidInputException {
        if (text == null || text.isBlank()) {
            throw new InvalidInputException("Status must not be empty.");
        }
        String key = text.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        if (key.equals("PENDING")) {
            key = "PENDING_ASSIGNMENT";
        }
        try {
            return valueOf(key);
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException(
                    "Unknown status '" + text.trim() + "'. Valid: pending, assigned, in progress, completed.");
        }
    }
}
