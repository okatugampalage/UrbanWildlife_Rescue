package wildlife.exception;
/** Raised when a CSV file or one of its rows is malformed. */
public class InvalidCsvDataException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public InvalidCsvDataException(String message) {
        super(message);
    }

    public InvalidCsvDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
