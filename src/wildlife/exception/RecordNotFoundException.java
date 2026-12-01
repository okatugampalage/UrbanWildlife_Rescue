package wildlife.exception;
/** Raised when an incident or team with the requested ID does not exist. */
public class RecordNotFoundException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public RecordNotFoundException(String message) {
        super(message);
    }
}
