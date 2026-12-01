package wildlife.exception;
/**
 * Raised when information that feeds the priority calculation (condition,
 * number of animals, danger flag, score or level) is invalid.
 */
public class InvalidPriorityException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public InvalidPriorityException(String message) {
        super(message);
    }

    public InvalidPriorityException(String message, Throwable cause) {
        super(message, cause);
    }
}
