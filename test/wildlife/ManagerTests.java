package wildlife;

import static wildlife.TestSupport.assertEquals;
import static wildlife.TestSupport.assertThrows;
import static wildlife.TestSupport.assertTrue;
import static wildlife.TestSupport.test;

import java.util.List;
import java.util.Set;
import wildlife.exception.DuplicateIncidentException;
import wildlife.exception.InvalidAnimalTypeException;
import wildlife.exception.InvalidPriorityException;
import wildlife.exception.InvalidStatusTransitionException;
import wildlife.exception.InvalidTeamException;
import wildlife.exception.MissingEquipmentException;
import wildlife.exception.MissingLocationException;
import wildlife.exception.TeamUnavailableException;
import wildlife.model.Animal;
import wildlife.model.AnimalCategory;
import wildlife.model.Condition;
import wildlife.model.Equipment;
import wildlife.model.IncidentStatus;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.model.TeamStatus;
import wildlife.service.IncidentManager;
/** Unit tests for reporting, validation, assignment rules and status changes. */
final class ManagerTests {

    private ManagerTests() {
    }

    static void run() {
        test("TC-10", "Reports receive unique sequential IDs and start Pending Assignment", () -> {
            IncidentManager m = new IncidentManager();
            RescueIncident a = m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "no", ""));
            RescueIncident b = m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "no", ""));
            assertEquals("INC-0001", a.getIncidentId(), "first id");
            assertEquals("INC-0002", b.getIncidentId(), "second id");
            assertEquals(IncidentStatus.PENDING_ASSIGNMENT, a.getStatus(), "status");
        });

        test("TC-11", "Invalid animal type is rejected", () -> {
            IncidentManager m = new IncidentManager();
            assertThrows(InvalidAnimalTypeException.class,
                    () -> m.reportIncident(TestData.request("dragon", "injured", "Elm Street", "1", "no", "")), "dragon");
            assertThrows(InvalidAnimalTypeException.class,
                    () -> m.reportIncident(TestData.request("", "injured", "Elm Street", "1", "no", "")), "empty type");
        });

        test("TC-12", "Missing location is rejected", () -> {
            IncidentManager m = new IncidentManager();
            assertThrows(MissingLocationException.class,
                    () -> m.reportIncident(TestData.request("bird", "injured", "  ", "1", "no", "")), "blank");
            assertThrows(MissingLocationException.class,
                    () -> m.reportIncident(TestData.request("bird", "injured", "unknown", "1", "no", "")), "unknown");
        });

        test("TC-13", "Invalid priority information (count, condition, danger) is rejected", () -> {
            IncidentManager m = new IncidentManager();
            assertThrows(InvalidPriorityException.class,
                    () -> m.reportIncident(TestData.request("bird", "injured", "Elm Street", "abc", "no", "")), "count text");
            assertThrows(InvalidPriorityException.class,
                    () -> m.reportIncident(TestData.request("bird", "injured", "Elm Street", "0", "no", "")), "count zero");
            assertThrows(InvalidPriorityException.class,
                    () -> m.reportIncident(TestData.request("bird", "sleepy", "Elm Street", "1", "no", "")), "condition");
            assertThrows(InvalidPriorityException.class,
                    () -> m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "maybe", "")), "danger");
            assertEquals(0, m.getIncidentCount(), "nothing stored for invalid reports");
        });

        test("TC-14", "Duplicate incident IDs are rejected", () -> {
            IncidentManager m = new IncidentManager();
            RescueIncident a = new RescueIncident("INC-0100", Animal.create(AnimalCategory.BIRD, Condition.INJURED, 1),
                    "Elm Street", false, Set.of(), "0771234567");
            m.addIncident(a);
            assertThrows(DuplicateIncidentException.class, () -> m.addIncident(a), "duplicate");
        });

        test("TC-15", "Assigning an unavailable team throws TeamUnavailableException", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 1));
            m.setTeamAvailability("T01", false);
            RescueIncident i = m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "no", ""));
            assertThrows(TeamUnavailableException.class, () -> m.assignTeam(i.getIncidentId(), "T01", null), "unavailable");
            assertEquals(IncidentStatus.PENDING_ASSIGNMENT, i.getStatus(), "incident stays pending");
        });

        test("TC-16", "Assigning a team without required equipment throws MissingEquipmentException", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 1));
            RescueIncident i = m.reportIncident(
                    TestData.request("bird", "injured", "Elm Street", "1", "no", "climbing equipment"));
            assertThrows(MissingEquipmentException.class, () -> m.assignTeam(i.getIncidentId(), "T01", null), "equipment");
        });

        test("TC-17", "Successful assignment updates incident, workload and team status", () -> {
            IncidentManager m = new IncidentManager();
            RescueTeam team = TestData.birdTeam("T01", 1);
            m.registerTeam(team);
            RescueIncident i = m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "no", "net"));
            m.assignTeam(i.getIncidentId(), "T01", null);
            assertEquals(IncidentStatus.ASSIGNED, i.getStatus(), "incident status");
            assertEquals("T01", i.getAssignedTeamId(), "assigned team");
            assertEquals(1, team.getWorkload(), "workload");
            assertEquals(TeamStatus.ASSIGNED, team.getStatus(), "team full -> Assigned");
            assertThrows(InvalidStatusTransitionException.class,
                    () -> m.assignTeam(i.getIncidentId(), "T01", null), "cannot assign twice");
        });

        test("TC-18", "Status life-cycle is enforced and completing frees the team", () -> {
            IncidentManager m = new IncidentManager();
            RescueTeam team = TestData.birdTeam("T01", 1);
            m.registerTeam(team);
            RescueIncident i = m.reportIncident(TestData.request("bird", "injured", "Elm Street", "1", "no", ""));
            assertThrows(InvalidStatusTransitionException.class,
                    () -> m.updateStatus(i.getIncidentId(), IncidentStatus.COMPLETED), "pending -> completed");
            m.assignTeam(i.getIncidentId(), "T01", null);
            assertThrows(InvalidStatusTransitionException.class,
                    () -> m.updateStatus(i.getIncidentId(), IncidentStatus.COMPLETED), "assigned -> completed");
            m.updateStatus(i.getIncidentId(), IncidentStatus.IN_PROGRESS);
            m.updateStatus(i.getIncidentId(), IncidentStatus.COMPLETED);
            assertEquals(0, team.getWorkload(), "workload released");
            assertEquals(TeamStatus.AVAILABLE, team.getStatus(), "team available again");
            assertThrows(InvalidStatusTransitionException.class,
                    () -> m.updateStatus(i.getIncidentId(), IncidentStatus.IN_PROGRESS), "completed is final");
        });

        test("TC-19", "With no suitable team the incident stays Pending Assignment", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.mammalTeam("T01", 1));
            RescueIncident i = m.reportIncident(TestData.request("reptile", "injured", "Elm Street", "1", "no", ""));
            assertTrue(m.assignBestTeam(i, null).isEmpty(), "no team assigned");
            assertEquals(IncidentStatus.PENDING_ASSIGNMENT, i.getStatus(), "status");
        });

        test("TC-20", "Invalid team information is rejected", () -> {
            Set<AnimalCategory> cats = Set.of(AnimalCategory.BIRD);
            Set<Skill> skills = Set.of(Skill.BIRD_HANDLING);
            assertThrows(InvalidTeamException.class,
                    () -> new RescueTeam("X1", List.of("A"), cats, skills, Set.of(), 1), "bad id");
            assertThrows(InvalidTeamException.class,
                    () -> new RescueTeam("T01", List.of(" "), cats, skills, Set.of(), 1), "no members");
            assertThrows(InvalidTeamException.class,
                    () -> new RescueTeam("T01", List.of("A"), Set.of(), skills, Set.of(), 1), "no categories");
            assertThrows(InvalidTeamException.class,
                    () -> new RescueTeam("T01", List.of("A"), cats, skills, Set.of(), 0), "capacity 0");
            assertThrows(InvalidTeamException.class, () -> Skill.parse("teleporting"), "unknown skill");
            IncidentManager m = new IncidentManager();
            m.registerTeam(new RescueTeam("T01", List.of("A"), cats, skills, Equipment.parseSet(""), 1));
            assertThrows(InvalidTeamException.class,
                    () -> m.registerTeam(new RescueTeam("T01", List.of("B"), cats, skills, Set.of(), 1)), "duplicate team");
        });
    }
}
