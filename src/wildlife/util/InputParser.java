package wildlife.util;

import java.util.regex.Pattern;
import wildlife.exception.InvalidInputException;
import wildlife.exception.InvalidPriorityException;
/** Central place for validating and converting text input (console and CSV). */
public final class InputParser {

    private static final int MAX_ANIMALS = 500;
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9][0-9 \\-]{6,17}");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");

    private InputParser() {
    }
    /**
     * Parses the number of animals.
     *
     * @throws InvalidPriorityException if not a whole number from 1 to 500
     */
    public static int parsePositiveInt(String text, String fieldName) throws InvalidPriorityException {
        try {
            int value = Integer.parseInt(text == null ? "" : text.trim());
            if (value < 1 || value > MAX_ANIMALS) {
                throw new InvalidPriorityException(fieldName + " must be between 1 and " + MAX_ANIMALS + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidPriorityException(fieldName + " must be a whole number (got '"
                    + (text == null ? "" : text.trim()) + "').", e);
        }
    }
    /**
     * Parses a yes/no answer (yes, y, true, no, n, false - any case).
     *
     * @throws InvalidPriorityException if the text is not a yes/no value
     */
    public static boolean parseYesNo(String text) throws InvalidPriorityException {
        String t = text == null ? "" : text.trim().toLowerCase();
        if (t.equals("yes") || t.equals("y") || t.equals("true")) {
            return true;
        }
        if (t.equals("no") || t.equals("n") || t.equals("false")) {
            return false;
        }
        throw new InvalidPriorityException("Immediate danger must be 'yes' or 'no' (got '" + t + "').");
    }
    /**
     * Parses an integer within an inclusive range.
     *
     * @throws InvalidInputException if not a number or out of range
     */
    public static int parseIntInRange(String text, int min, int max, String fieldName)
            throws InvalidInputException {
        try {
            int value = Integer.parseInt(text == null ? "" : text.trim());
            if (value < min || value > max) {
                throw new InvalidInputException(fieldName + " must be between " + min + " and " + max + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a number (got '"
                    + (text == null ? "" : text.trim()) + "').");
        }
    }
    /**
     * Validates reporter contact details as a phone number or e-mail address.
     *
     * @return the trimmed contact text
     * @throws InvalidInputException if neither format matches
     */
    public static String validateContact(String text) throws InvalidInputException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            throw new InvalidInputException("Reporter contact details are required.");
        }
        if (!PHONE.matcher(t).matches() && !EMAIL.matcher(t).matches()) {
            throw new InvalidInputException("Contact must be a phone number (7-18 digits) or an e-mail address.");
        }
        return t;
    }
}
