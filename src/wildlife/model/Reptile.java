package wildlife.model;
/** A reptile (or reptiles) involved in an incident. */
public class Reptile extends Animal {

    public Reptile(Condition condition, int count) {
        super(AnimalCategory.REPTILE, condition, count);
    }

    @Override
    public Skill getHandlingSkill() {
        return Skill.REPTILE_HANDLING;
    }

    @Override
    public String getHandlingGuidance() {
        return "Never handle bare-handed; use tongs or a secure container and keep the animal warm.";
    }
}
