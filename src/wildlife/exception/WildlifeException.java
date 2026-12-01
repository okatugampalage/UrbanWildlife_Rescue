package wildlife.exception;
/**
 * Base class of every checked exception raised by the Urban Wildlife Rescue
 * Coordination System. Catching this single type lets the user interface
 * report any business or data problem without crashing the application.
 */
public class WildlifeException extends Exception {
    private static final long serialVersionUID = 1L;
    /**
     * Creates an exception with a message.
     *
     * @param message human readable description of the problem
     */
    public WildlifeException(String message) {
        super(message);
    }
    /**
     * Creates an exception with a message and the underlying cause.
     *
     * @param message human readable description of the problem
     * @param cause   the original exception
     */
    public WildlifeException(String message, Throwable cause) {
        super(message, cause);
    }
}