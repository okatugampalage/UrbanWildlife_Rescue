package wildlife.model;

import java.util.EnumSet;
import java.util.Set;
/**
 * Abstract description of the animal(s) involved in an incident.
 * Concrete subclasses ({@link Bird}, {@link Reptile}, {@link Mammal}) supply
 * the handling skill and guidance through polymorphic methods.
 */
public abstract class Animal {

    private final AnimalCategory category;
    private final Condition condition;
    private final int count;
    /**
     * @param category the animal category
     * @param condition the reported condition
     * @param count number of animals (at least 1)
     * @throws IllegalArgumentException if an argument is null or the count is below 1
     */
    protected Animal(AnimalCategory category, Condition condition, int count) {
        if (category == null || condition == null) {
            throw new IllegalArgumentException("Category and condition must not be null.");
        }
        if (count < 1) {
            throw new IllegalArgumentException("Animal count must be at least 1.");
        }
        this.category = category;
        this.condition = condition;
        this.count = count;
    }
    /**
     * Factory method that returns the correct subclass for a category.
     *
     * @return a {@link Bird}, {@link Reptile} or {@link Mammal}
     */
    public static Animal create(AnimalCategory category, Condition condition, int count) {
        return switch (category) {
            case BIRD -> new Bird(condition, count);
            case REPTILE -> new Reptile(condition, count);
            case MAMMAL -> new Mammal(condition, count);
        };
    }

    /** @return the species-specific handling skill a team needs */
    public abstract Skill getHandlingSkill();

    /** @return short safety and handling advice shown to the coordinator */
    public abstract String getHandlingGuidance();
    /**
     * All skills a team must hold: the handling skill of the species plus
     * skills implied by the condition (first aid for injuries, extraction for trapped animals).
     */
    public Set<Skill> getRequiredSkills() {
        Set<Skill> skills = EnumSet.of(getHandlingSkill());
        if (condition == Condition.INJURED) {
            skills.add(Skill.FIRST_AID);
        } else if (condition == Condition.TRAPPED) {
            skills.add(Skill.TRAPPED_RESCUE);
        }
        return skills;
    }

    public AnimalCategory getCategory() {
        return category;
    }

    public Condition getCondition() {
        return condition;
    }

    public int getCount() {
        return count;
    }

    @Override
    public String toString() {
        return count + " x " + category.getLabel() + " (" + condition.getLabel() + ")";
    }
}
