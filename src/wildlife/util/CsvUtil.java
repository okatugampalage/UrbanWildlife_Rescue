package wildlife.util;

import java.util.ArrayList;
import java.util.List;
import wildlife.exception.InvalidCsvDataException;

/** Small helper for reading and writing one CSV line, including quoted fields. */
public final class CsvUtil {

    private CsvUtil() {
    }
    /**
     * Splits one CSV line into fields. Fields may be wrapped in double quotes
     * to contain commas; a doubled quote inside a quoted field is a literal quote.
     *
     * @throws InvalidCsvDataException if a quoted field is not closed
     */
    public static List<String> parseLine(String line) throws InvalidCsvDataException {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new InvalidCsvDataException("Unterminated quoted field.");
        }
        fields.add(current.toString());
        return fields;
    }

    /** Wraps a value in quotes when it contains a comma or quote; flattens line breaks. */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String clean = value.replace("\r", " ").replace("\n", " ");
        if (clean.contains(",") || clean.contains("\"")) {
            return "\"" + clean.replace("\"", "\"\"") + "\"";
        }
        return clean;
    }

    /** Escapes and joins values into one CSV line. */
    public static String join(String... values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(values[i]));
        }
        return sb.toString();
    }
}
