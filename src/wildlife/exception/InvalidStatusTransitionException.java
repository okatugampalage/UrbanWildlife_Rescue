package wildlife.exception;
/** Raised when an incident status change is not allowed by the life-cycle rules. */
public class InvalidStatusTransitionException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
