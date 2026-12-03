package wildlife;

import static wildlife.TestSupport.assertEquals;
import static wildlife.TestSupport.assertTrue;
import static wildlife.TestSupport.test;

import java.util.List;
import java.util.Optional;
import wildlife.model.PriorityLevel;
import wildlife.model.RescueIncident;
import wildlife.service.IncidentManager;
import wildlife.service.PriorityCalculator;
import wildlife.service.TeamMatch;
import wildlife.service.TeamMatcher;
/** Unit tests for priority classification and rescue-team matching. */
final class PriorityAndMatchingTests {

    private PriorityAndMatchingTests() {
    }

    static void run() {
        PriorityCalculator calculator = new PriorityCalculator();

        test("TC-01", "Injured bird in danger at a bridge scores 75 (Critical)", () -> {
            IncidentManager m = new IncidentManager();
            RescueIncident i = m.reportIncident(TestData.request("bird", "injured", "Main Street Bridge", "1", "yes", ""));
            assertEquals(75, i.getPriorityScore(), "score");
            assertEquals(PriorityLevel.CRITICAL, i.getPriorityLevel(), "level");
        });

        test("TC-02", "Displaced animal, no danger, quiet place is Low", () -> {
            IncidentManager m = new IncidentManager();
            RescueIncident i = m.reportIncident(TestData.request("mammal", "displaced", "Oak Avenue Garden", "1", "no", ""));
            assertEquals(10, i.getPriorityScore(), "score");
            assertEquals(PriorityLevel.LOW, i.getPriorityLevel(), "level");
        });

        test("TC-03", "Number-of-animals points: 1->0, 2->6, 3->12, 5->20", () -> {
            assertEquals(0, calculator.countPoints(1), "1 animal");
            assertEquals(6, calculator.countPoints(2), "2 animals");
            assertEquals(12, calculator.countPoints(3), "3 animals");
            assertEquals(20, calculator.countPoints(5), "5 animals");
        });

        test("TC-04", "Score boundaries map to the correct level", () -> {
            assertEquals(PriorityLevel.LOW, PriorityCalculator.classify(29), "29");
            assertEquals(PriorityLevel.MEDIUM, PriorityCalculator.classify(30), "30");
            assertEquals(PriorityLevel.HIGH, PriorityCalculator.classify(50), "50");
            assertEquals(PriorityLevel.CRITICAL, PriorityCalculator.classify(70), "70");
            assertEquals(PriorityLevel.CRITICAL, PriorityCalculator.classify(100), "100");
        });

        test("TC-05", "Critical incidents sort before lower-priority incidents", () -> {
            IncidentManager m = new IncidentManager();
            m.reportIncident(TestData.request("bird", "displaced", "Oak Avenue Garden", "1", "no", ""));
            RescueIncident critical = m.reportIncident(
                    TestData.request("bird", "injured", "Highway Junction 5", "4", "yes", ""));
            m.reportIncident(TestData.request("mammal", "abandoned", "Elm Street", "2", "no", ""));
            assertEquals(critical, m.getIncidentsByPriority().get(0), "first incident");
        });

        test("TC-06", "Only teams that handle the animal category are suitable", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 2));
            m.registerTeam(TestData.mammalTeam("T02", 2));
            RescueIncident i = m.reportIncident(TestData.request("bird", "displaced", "Oak Avenue Garden", "1", "no", ""));
            List<TeamMatch> matches = m.findTeamsFor(i);
            assertEquals(1, matches.size(), "number of matches");
            assertEquals("T01", matches.get(0).getTeam().getTeamId(), "team");
        });

        test("TC-07", "A team without the required equipment is rejected with a reason", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 2));
            RescueIncident i = m.reportIncident(
                    TestData.request("bird", "displaced", "Oak Avenue Garden", "1", "no", "climbing equipment"));
            assertTrue(m.findTeamsFor(i).isEmpty(), "no suitable team expected");
            Optional<String> reason = new TeamMatcher().rejectionReason(i, m.getTeam("T01"));
            assertTrue(reason.isPresent() && reason.get().contains("missing equipment"), "reason: " + reason);
        });

        test("TC-08", "An unavailable team is excluded", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 2));
            m.setTeamAvailability("T01", false);
            RescueIncident i = m.reportIncident(TestData.request("bird", "displaced", "Oak Avenue Garden", "1", "no", ""));
            assertTrue(m.findTeamsFor(i).isEmpty(), "unavailable team must not match");
        });

        test("TC-09", "The team with the lower workload is ranked first", () -> {
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 2));
            m.registerTeam(TestData.birdTeam("T02", 2));
            RescueIncident first = m.reportIncident(TestData.request("bird", "displaced", "Oak Avenue Garden", "1", "no", ""));
            m.assignTeam(first.getIncidentId(), "T01", null);
            RescueIncident second = m.reportIncident(TestData.request("bird", "displaced", "Elm Street", "1", "no", ""));
            List<TeamMatch> matches = m.findTeamsFor(second);
            assertEquals("T02", matches.get(0).getTeam().getTeamId(), "best team");
        });
    }
}
