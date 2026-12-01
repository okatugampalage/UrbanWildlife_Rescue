package wildlife.exception;

/** Raised when a file cannot be read or written (wraps the underlying IOException). */
public class FileOperationException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public FileOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
