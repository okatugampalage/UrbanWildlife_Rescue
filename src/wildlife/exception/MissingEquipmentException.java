package wildlife.exception;
/** Raised when a team that lacks the equipment required by an incident is assigned to it. */
public class MissingEquipmentException extends WildlifeException {

    private static final long serialVersionUID = 1L;

    public MissingEquipmentException(String message) {
        super(message);
    }
}
