package wildlife.exception;
/** Raised when an incident ID is already present in the system. */
public class DuplicateIncidentException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public DuplicateIncidentException(String message) {
        super(message);
    }
}
