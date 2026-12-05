package wildlife;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import wildlife.exception.WildlifeException;
import wildlife.io.FileManager;
import wildlife.io.LoadResult;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.service.IncidentManager;
import wildlife.ui.ConsoleUI;
import wildlife.ui.DemoRunner;

/**
 * Entry point of the Urban Wildlife Rescue Coordination System.
 *
 * <pre>
 *   java -cp out wildlife.Main                 interactive console menu
 *   java -cp out wildlife.Main --demo          concurrency demonstration only (nothing is saved)
 *   java -cp out wildlife.Main --data folder   use another data folder
 * </pre>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Path dataDir = Path.of("data");
        boolean demoOnly = false;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--demo")) {
                demoOnly = true;
            } else if (args[i].equals("--data") && i + 1 < args.length) {
                dataDir = Path.of(args[++i]);
            } else {
                System.out.println("Usage: java -cp out wildlife.Main [--demo] [--data <folder>]");
                return;
            }
        }

        PrintStream out = System.out;
        FileManager fileManager = new FileManager();
        IncidentManager manager = new IncidentManager();
        loadData(fileManager, manager, dataDir, out);

        if (demoOnly) {
            new DemoRunner(manager, out).run();
        } else {
            new ConsoleUI(System.in, out, manager, fileManager, dataDir).run();
        }
    }

    /** Loads teams then incidents; problems are reported but never stop the program. */
    private static void loadData(FileManager fileManager, IncidentManager manager, Path dataDir, PrintStream out) {
        Path teamFile = dataDir.resolve("teams.csv");
        Path incidentFile = dataDir.resolve("incidents.csv");
        try {
            LoadResult<RescueTeam> teams = fileManager.loadTeams(teamFile);
            for (RescueTeam team : teams.getItems()) {
                try {
                    manager.registerTeam(team);
                } catch (WildlifeException e) {
                    out.println("Team skipped: " + e.getMessage());
                }
            }
            teams.getErrors().forEach(e -> out.println("Team data warning - " + e));
        } catch (WildlifeException e) {
            out.println("Could not load teams: " + e.getMessage());
        }
        try {
            LoadResult<RescueIncident> incidents = fileManager.loadIncidents(incidentFile);
            for (RescueIncident incident : incidents.getItems()) {
                try {
                    manager.addIncident(incident);
                } catch (WildlifeException e) {
                    out.println("Incident skipped: " + e.getMessage());
                }
            }
            incidents.getErrors().forEach(e -> out.println("Incident data warning - " + e));
        } catch (WildlifeException e) {
            out.println("Could not load incidents: " + e.getMessage()
                    + (Files.exists(incidentFile) ? "" : " (starting with an empty list)"));
        }
        manager.reconcileAssignments().forEach(w -> out.println("Data warning - " + w));
        out.println("Loaded " + manager.getTeams().size() + " team(s) and " + manager.getIncidentCount()
                + " incident(s) from " + dataDir.toAbsolutePath().normalize());
    }
}
