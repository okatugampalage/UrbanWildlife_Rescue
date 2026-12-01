package wildlife.model;

import wildlife.exception.InvalidAnimalTypeException;
/** The animal categories supported by the rescue organisation. */
public enum AnimalCategory {
    BIRD, REPTILE, MAMMAL;
    /**
     * Converts free text into a category.
     *
     * @param text user or file input such as "bird" or " Mammal "
     * @return the matching category
     * @throws InvalidAnimalTypeException if the text is empty or unknown
     */
    public static AnimalCategory parse(String text) throws InvalidAnimalTypeException {
        if (text == null || text.isBlank()) {
            throw new InvalidAnimalTypeException("Animal type must not be empty.");
        }
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidAnimalTypeException(
                    "Unknown animal type '" + text.trim() + "'. Valid types: bird, reptile, mammal.", e);
        }
    }
    /** @return a capitalised label such as "Bird" for display */
    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
