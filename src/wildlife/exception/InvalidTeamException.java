package wildlife.exception;
/**
 * Raised when rescue-team information is invalid (bad ID, no members,
 * unknown skill or status, duplicate team) or when a team is not able to
 * handle an incident because of its categories or skills.
 */
public class InvalidTeamException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public InvalidTeamException(String message) {
        super(message);
    }

    public InvalidTeamException(String message, Throwable cause) {
        super(message, cause);
    }
}
