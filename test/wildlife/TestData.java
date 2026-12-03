package wildlife;

import java.util.List;
import java.util.Set;
import wildlife.exception.WildlifeException;
import wildlife.model.AnimalCategory;
import wildlife.model.Equipment;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.service.ReportRequest;
/** Factory methods that build small, valid objects for the tests. */
final class TestData {

    private TestData() {
    }

    static ReportRequest request(String type, String condition, String location, String count,
                                 String danger, String requirements) {
        return new ReportRequest(type, condition, location, count, danger, requirements, "0771234567");
    }

    static RescueTeam birdTeam(String id, int max) throws WildlifeException {
        return new RescueTeam(id, List.of("Member One"), Set.of(AnimalCategory.BIRD),
                Set.of(Skill.BIRD_HANDLING, Skill.FIRST_AID, Skill.TRAPPED_RESCUE),
                Equipment.parseSet("animal carrier;net"), max);
    }

    static RescueTeam mammalTeam(String id, int max) throws WildlifeException {
        return new RescueTeam(id, List.of("Member Two"), Set.of(AnimalCategory.MAMMAL),
                Set.of(Skill.MAMMAL_HANDLING, Skill.FIRST_AID), Equipment.parseSet("animal carrier"), max);
    }
}
