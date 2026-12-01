package wildlife.exception;
/** Raised when an incident is reported without a usable location. */
public class MissingLocationException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public MissingLocationException(String message) {
        super(message);
    }
}
