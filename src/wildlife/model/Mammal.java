package wildlife.model;
/** A mammal (or mammals) involved in an incident. */
public class Mammal extends Animal {

    public Mammal(Condition condition, int count) {
        super(AnimalCategory.MAMMAL, condition, count);
    }

    @Override
    public Skill getHandlingSkill() {
        return Skill.MAMMAL_HANDLING;
    }

    @Override
    public String getHandlingGuidance() {
        return "Keep a calm distance, wear gloves, cover with a towel and use a secure carrier.";
    }
}
