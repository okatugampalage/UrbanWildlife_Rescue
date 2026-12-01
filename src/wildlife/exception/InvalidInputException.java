package wildlife.exception;

/** Raised for general invalid user input such as a bad menu choice or contact detail. */
public class InvalidInputException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public InvalidInputException(String message) {
        super(message);
    }
}
