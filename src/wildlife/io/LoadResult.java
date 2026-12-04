package wildlife.io;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of loading a CSV file: the rows that were valid and a message for every
 * row that was rejected, so one bad line never blocks the rest of the file.
 *
 * @param <T> the type of object created from each valid row
 */
public class LoadResult<T> {

    private final List<T> items = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    void addItem(T item) {
        items.add(item);
    }

    void addError(String message) {
        errors.add(message);
    }

    public List<T> getItems() {
        return items;
    }

    public List<String> getErrors() {
        return errors;
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
