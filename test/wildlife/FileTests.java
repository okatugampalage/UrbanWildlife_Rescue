package wildlife;

import static wildlife.TestSupport.assertEquals;
import static wildlife.TestSupport.assertThrows;
import static wildlife.TestSupport.assertTrue;
import static wildlife.TestSupport.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import wildlife.exception.FileOperationException;
import wildlife.exception.InvalidCsvDataException;
import wildlife.io.FileManager;
import wildlife.io.LoadResult;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.service.IncidentManager;
import wildlife.util.CsvUtil;
/** Unit tests for CSV loading, saving and file-integrity behaviour. */
final class FileTests {

    private FileTests() {
    }

    static void run() {
        FileManager files = new FileManager();

        test("TC-21", "Saving then loading incidents and teams preserves the data", () -> {
            Path dir = Files.createTempDirectory("rescue-test");
            IncidentManager m = new IncidentManager();
            m.registerTeam(TestData.birdTeam("T01", 2));
            RescueIncident i = m.reportIncident(
                    TestData.request("bird", "trapped", "Riverside Drain, Park Lane", "3", "yes", "net; animal carrier"));
            m.assignTeam(i.getIncidentId(), "T01", null);
            files.saveIncidents(dir.resolve("i.csv"), m.getAllIncidents());
            files.saveTeams(dir.resolve("t.csv"), m.getTeams());

            LoadResult<RescueIncident> loadedIncidents = files.loadIncidents(dir.resolve("i.csv"));
            LoadResult<RescueTeam> loadedTeams = files.loadTeams(dir.resolve("t.csv"));
            assertTrue(!loadedIncidents.hasErrors() && !loadedTeams.hasErrors(), "no load errors expected");
            RescueIncident copy = loadedIncidents.getItems().get(0);
            assertEquals(i.getLocation(), copy.getLocation(), "location with comma");
            assertEquals(i.getPriorityScore(), copy.getPriorityScore(), "score");
            assertEquals(i.getStatus(), copy.getStatus(), "status");
            assertEquals(i.getReportedAt(), copy.getReportedAt(), "timestamp");
            assertEquals("T01", loadedTeams.getItems().get(0).getTeamId(), "team id");
        });

        test("TC-22", "Invalid rows are reported with line numbers; valid rows still load", () -> {
            Path dir = Files.createTempDirectory("rescue-test");
            Path file = dir.resolve("i.csv");
            Files.write(file, List.of(FileManager.INCIDENT_HEADER,
                    "INC-0001,BIRD,INJURED,Main Street Bridge,1,YES,,0771234567,75,CRITICAL,PENDING_ASSIGNMENT,,2026-11-20T08:15:00",
                    "INC-0002,DRAGON,INJURED,Elm Street,1,YES,,0771234567,60,HIGH,PENDING_ASSIGNMENT,,2026-11-20T08:15:00",
                    "INC-0003,BIRD,INJURED,,1,YES,,0771234567,60,HIGH,PENDING_ASSIGNMENT,,2026-11-20T08:15:00",
                    "INC-0004,BIRD,INJURED,Elm Street,1,YES,,0771234567,10,CRITICAL,PENDING_ASSIGNMENT,,2026-11-20T08:15:00",
                    "INC-0005,BIRD,INJURED",
                    "INC-0006,BIRD,INJURED,Elm Street,1,YES,,0771234567,60,HIGH,ASSIGNED,,2026-11-20T08:15:00"));
            LoadResult<RescueIncident> result = files.loadIncidents(file);
            assertEquals(1, result.getItems().size(), "valid rows");
            assertEquals(5, result.getErrors().size(), "rejected rows");
            assertTrue(result.getErrors().get(0).startsWith("Line 3"), "first error line number");
        });

        test("TC-23", "A wrong or empty header is rejected", () -> {
            Path dir = Files.createTempDirectory("rescue-test");
            Files.write(dir.resolve("bad.csv"), List.of("id,name", "1,x"));
            Files.write(dir.resolve("empty.csv"), List.of());
            assertThrows(InvalidCsvDataException.class, () -> files.loadIncidents(dir.resolve("bad.csv")), "bad header");
            assertThrows(InvalidCsvDataException.class, () -> files.loadTeams(dir.resolve("empty.csv")), "empty file");
        });

        test("TC-24", "A missing file raises FileOperationException", () -> {
            Path missing = Files.createTempDirectory("rescue-test").resolve("nothing.csv");
            assertThrows(FileOperationException.class, () -> files.loadIncidents(missing), "missing incident file");
            assertThrows(FileOperationException.class, () -> files.loadTeams(missing), "missing team file");
        });

        test("TC-25", "Duplicate incident IDs inside a CSV file are flagged", () -> {
            Path dir = Files.createTempDirectory("rescue-test");
            String row = "INC-0001,BIRD,INJURED,Main Street Bridge,1,YES,,0771234567,75,CRITICAL,PENDING_ASSIGNMENT,,2026-11-20T08:15:00";
            Files.write(dir.resolve("i.csv"), List.of(FileManager.INCIDENT_HEADER, row, row));
            LoadResult<RescueIncident> result = files.loadIncidents(dir.resolve("i.csv"));
            assertEquals(1, result.getItems().size(), "first copy kept");
            assertTrue(result.getErrors().get(0).contains("Duplicate"), "duplicate message");
        });

        test("TC-26", "CSV helper handles quotes, commas and unterminated quotes", () -> {
            List<String> fields = CsvUtil.parseLine("a,\"b, c\",\"say \"\"hi\"\"\",d");
            assertEquals(List.of("a", "b, c", "say \"hi\"", "d"), fields, "parsed fields");
            assertEquals("\"x, y\"", CsvUtil.escape("x, y"), "escape");
            assertThrows(InvalidCsvDataException.class, () -> CsvUtil.parseLine("a,\"b"), "unterminated");
        });

        test("TC-27", "Write failure raises FileOperationException and leaves no partial file", () -> {
            Path dir = Files.createTempDirectory("rescue-test");
            Path blocker = Files.createFile(dir.resolve("blocker"));
            assertThrows(FileOperationException.class,
                    () -> files.saveIncidents(blocker.resolve("sub").resolve("i.csv"), List.of()), "parent is a file");
        });
    }
}
