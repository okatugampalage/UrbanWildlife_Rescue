package wildlife.model;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * An item of rescue equipment such as "animal carrier" or "climbing equipment".
 * Names are normalised (trimmed, lower case) so that matching is case-insensitive.
 * The class is immutable, which makes it safe to share between threads.
 */
public final class Equipment {

    private final String name;

    /**
     * @param name equipment name; must not be blank
     * @throws IllegalArgumentException if the name is null or blank
     */
    public Equipment(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Equipment name must not be empty.");
        }
        this.name = name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /** @return the normalised equipment name */
    public String getName() {
        return name;
    }

    /**
     * Parses a list separated by semicolons or commas into a set of equipment.
     *
     * @param text list such as "net; animal carrier" (null or blank gives an empty set)
     * @return an insertion-ordered set of equipment
     */
    public static Set<Equipment> parseSet(String text) {
        Set<Equipment> result = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return result;
        }
        for (String part : text.split("[;,]")) {
            if (!part.isBlank()) {
                result.add(new Equipment(part));
            }
        }
        return result;
    }

    /**
     * Joins equipment names with a separator.
     *
     * @param items     equipment to join
     * @param separator text placed between names
     */
    public static String join(Collection<Equipment> items, String separator) {
        StringBuilder sb = new StringBuilder();
        for (Equipment e : items) {
            if (sb.length() > 0) {
                sb.append(separator);
            }
            sb.append(e.name);
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Equipment)) {
            return false;
        }
        return name.equals(((Equipment) o).name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }

    @Override
    public String toString() {
        return name;
    }
}
