package wildlife.model;
/** A bird (or birds) involved in an incident. */
public class Bird extends Animal {

    public Bird(Condition condition, int count) {
        super(AnimalCategory.BIRD, condition, count);
    }

    @Override
    public Skill getHandlingSkill() {
        return Skill.BIRD_HANDLING;
    }

    @Override
    public String getHandlingGuidance() {
        return "Place in a dark, ventilated carrier; keep noise low and do not offer food or water.";
    }
}
