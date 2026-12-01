package wildlife.exception;
/** Raised when the coordinator tries to assign a team that is unavailable or at full capacity. */
public class TeamUnavailableException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public TeamUnavailableException(String message) {
        super(message);
    }
}
