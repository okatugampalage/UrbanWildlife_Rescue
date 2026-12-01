package wildlife.exception;
/** Raised when an animal type is empty or not one of the supported categories. */
public class InvalidAnimalTypeException extends WildlifeException {
    private static final long serialVersionUID = 1L;

    public InvalidAnimalTypeException(String message) {
        super(message);
    }

    public InvalidAnimalTypeException(String message, Throwable cause) {
        super(message, cause);
    }
}