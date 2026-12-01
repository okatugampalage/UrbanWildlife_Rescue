package wildlife.model;

import wildlife.exception.InvalidTeamException;
/** Rescue skills a team may hold and an incident may require. */
public enum Skill {
    FIRST_AID("First aid"),
    TRAPPED_RESCUE("Trapped-animal extraction"),
    BIRD_HANDLING("Bird handling"),
    REPTILE_HANDLING("Reptile handling"),
    MAMMAL_HANDLING("Mammal handling"),
    CLIMBING("Climbing"),
    WATER_RESCUE("Water rescue");

    private final String label;

    Skill(String label) {
        this.label = label;
    }
    /** @return human readable skill name */
    public String getLabel() {
        return label;
    }
    /**
     * Converts free text such as "first aid" or "BIRD_HANDLING" into a skill.
     *
     * @throws InvalidTeamException if the text is empty or unknown
     */
    public static Skill parse(String text) throws InvalidTeamException {
        if (text == null || text.isBlank()) {
            throw new InvalidTeamException("Skill must not be empty.");
        }
        String key = text.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        try {
            return valueOf(key);
        } catch (IllegalArgumentException e) {
            throw new InvalidTeamException("Unknown skill '" + text.trim() + "'. Valid skills: "
                    + validNames() + ".", e);
        }
    }
    /** @return comma separated list of all valid skill names in lower case */
    public static String validNames() {
        StringBuilder sb = new StringBuilder();
        for (Skill s : values()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(s.name().toLowerCase().replace('_', ' '));
        }
        return sb.toString();
    }
}
