package wildlife.ui;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import wildlife.exception.FileOperationException;
import wildlife.exception.InvalidStatusTransitionException;
import wildlife.exception.InvalidTeamException;
import wildlife.exception.WildlifeException;
import wildlife.io.FileManager;
import wildlife.io.LoadResult;
import wildlife.model.AnimalCategory;
import wildlife.model.Condition;
import wildlife.model.Equipment;
import wildlife.model.IncidentStatus;
import wildlife.model.RescueCoordinator;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.service.IncidentManager;
import wildlife.service.ReportRequest;
import wildlife.service.TeamMatch;
import wildlife.util.AppLogger;
import wildlife.util.InputParser;

/**
 * Menu-driven console interface for reporters, coordinators and rescue teams.
 * Every prompt validates its input and asks again instead of crashing; all
 * business exceptions are caught and shown as readable messages.
 */
public class ConsoleUI {

    /** Validates one line of text and converts it to a value. */
    @FunctionalInterface
    private interface Validator<T> {
        T apply(String text) throws WildlifeException;
    }

    private static final Logger LOG = AppLogger.get(ConsoleUI.class);
    private static final String INCIDENT_FILE = "incidents.csv";
    private static final String TEAM_FILE = "teams.csv";
    private static final String REPORT_FILE = "rescue_report.txt";

    private final Scanner in;
    private final PrintStream out;
    private final IncidentManager manager;
    private final FileManager fileManager;
    private final Path dataDir;
    private final RescueCoordinator coordinator = new RescueCoordinator("C01", "Rescue Coordinator");

    /**
     * @param input       source of user input (System.in or a test stream)
     * @param out         destination for all output
     * @param manager     the incident manager
     * @param fileManager the file manager used for saving
     * @param dataDir     folder that holds the CSV files
     */
    public ConsoleUI(InputStream input, PrintStream out, IncidentManager manager,
                     FileManager fileManager, Path dataDir) {
        this.in = new Scanner(input);
        this.out = out;
        this.manager = manager;
        this.fileManager = fileManager;
        this.dataDir = dataDir;
    }

    /** Runs the menu loop until the user exits or the input ends. */
    public void run() {
        out.println("==============================================");
        out.println("  URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
        out.println("==============================================");
        boolean running = true;
        while (running) {
            printMenu();
            try {
                int choice = prompt("Enter your choice",
                        text -> InputParser.parseIntInRange(text, 0, 11, "Menu choice"));
                running = handle(choice);
            } catch (NoSuchElementException e) {
                out.println("\nInput closed - saving and exiting.");
                running = false;
            }
        }
        persist();
        out.println("Data saved. Goodbye.");
    }

    private void printMenu() {
        out.println("\n--- MAIN MENU ---");
        out.println(" 1. Report a new incident");
        out.println(" 2. List incidents (highest priority first)");
        out.println(" 3. View incident details");
        out.println(" 4. Register a rescue team");
        out.println(" 5. List rescue teams");
        out.println(" 6. Search suitable teams for an incident");
        out.println(" 7. Assign a team to an incident");
        out.println(" 8. Update incident status");
        out.println(" 9. Generate rescue report");
        out.println("10. Run concurrency demonstration");
        out.println("11. Set a team available / unavailable");
        out.println(" 0. Save and exit");
    }

    /** @return false when the user chose to exit */
    private boolean handle(int choice) {
        try {
            switch (choice) {
                case 1 -> reportIncident();
                case 2 -> listIncidents();
                case 3 -> viewIncident();
                case 4 -> registerTeam();
                case 5 -> listTeams();
                case 6 -> searchTeams();
                case 7 -> assignTeam();
                case 8 -> updateStatus();
                case 9 -> generateReport();
                case 10 -> runDemoIsolated();
                case 11 -> toggleTeam();
                default -> {
                    return false;
                }
            }
        } catch (WildlifeException e) {
            out.println("ERROR: " + e.getMessage());
        } catch (NoSuchElementException e) {
            throw e; // input stream closed: let run() save and exit
        } catch (RuntimeException e) {
            // Safety net: an unexpected bug must never terminate the coordinator's session.
            LOG.log(Level.SEVERE, "Unexpected error in menu option " + choice, e);
            out.println("UNEXPECTED ERROR: " + e + " (the details were written to the log file).");
        }
        return true;
    }

    // ------------------------------------------------------------------ actions

    private void reportIncident() throws WildlifeException {
        out.println("\n--- Report a new incident ---");
        String type = prompt("Animal type (bird / reptile / mammal)", text -> {
            AnimalCategory.parse(text);
            return text;
        });
        String condition = prompt("Condition (injured / trapped / displaced / abandoned)", text -> {
            Condition.parse(text);
            return text;
        });
        String location = prompt("Approximate location", RescueIncident::validateLocation);
        String count = prompt("Number of animals", text -> {
            InputParser.parsePositiveInt(text, "Number of animals");
            return text;
        });
        String danger = prompt("Immediate danger (yes / no)", text -> {
            InputParser.parseYesNo(text);
            return text;
        });
        String requirements = prompt("Special requirements, comma separated (press Enter for none)", text -> text);
        String contact = prompt("Reporter contact (phone number or e-mail)", InputParser::validateContact);

        RescueIncident incident = manager.reportIncident(
                new ReportRequest(type, condition, location, count, danger, requirements, contact));
        persist();
        out.println("\nIncident recorded with ID " + incident.getIncidentId());
        out.println("Priority: " + incident.getPriorityLevel().getLabel() + " (score "
                + incident.getPriorityScore() + ")  " + manager.explainPriority(incident));
        showMatches(incident);
    }

    private void listIncidents() {
        List<RescueIncident> incidents = manager.getIncidentsByPriority();
        out.println("\n" + incidents.size() + " incident(s), highest priority first:");
        out.printf("%-9s %-8s %-10s %-26s %5s %-9s %-19s %-5s%n", "ID", "Animal", "Condition", "Location",
                "Score", "Priority", "Status", "Team");
        for (RescueIncident i : incidents) {
            out.printf("%-9s %-8s %-10s %-26s %5d %-9s %-19s %-5s%n", i.getIncidentId(),
                    i.getAnimal().getCategory().getLabel(), i.getAnimal().getCondition().getLabel(),
                    shorten(i.getLocation(), 26), i.getPriorityScore(), i.getPriorityLevel().getLabel(),
                    i.getStatus().getLabel(), i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId());
        }
    }

    private void viewIncident() throws WildlifeException {
        RescueIncident i = manager.getIncident(prompt("Incident ID (e.g. INC-0001)", text -> text));
        out.println("\nIncident        : " + i.getIncidentId());
        out.println("Animals         : " + i.getAnimal());
        out.println("Location        : " + i.getLocation());
        out.println("Immediate danger: " + (i.hasImmediateDanger() ? "Yes" : "No"));
        out.println("Requirements    : " + (i.getSpecialRequirements().isEmpty() ? "none"
                : Equipment.join(i.getSpecialRequirements(), ", ")));
        out.println("Required skills : " + i.getAnimal().getRequiredSkills());
        out.println("Reporter        : " + i.getReporterContact());
        out.println("Reported at     : " + i.getReportedAt());
        out.println("Priority        : " + i.getPriorityLevel().getLabel() + " (" + manager.explainPriority(i) + ")");
        out.println("Status          : " + i.getStatus().getLabel()
                + (i.getAssignedTeamId() == null ? "" : " - team " + i.getAssignedTeamId()));
        out.println("Handling advice : " + i.getAnimal().getHandlingGuidance());
    }

    private void registerTeam() throws WildlifeException {
        out.println("\n--- Register a rescue team ---");
        String id = prompt("Team ID (letter T and 2-3 digits, e.g. T07)", text -> {
            String normalised = RescueTeam.validateId(text);
            if (manager.hasTeam(normalised)) {
                throw new InvalidTeamException("Team " + normalised + " is already registered.");
            }
            return normalised;
        });
        List<String> members = prompt("Team members, comma separated", text -> {
            List<String> names = splitCommas(text);
            if (names.isEmpty()) {
                throw new InvalidTeamException("At least one team member is required.");
            }
            return names;
        });
        Set<AnimalCategory> categories = prompt("Animal categories handled (bird, reptile, mammal)", text -> {
            Set<AnimalCategory> set = EnumSet.noneOf(AnimalCategory.class);
            for (String part : splitCommas(text)) {
                set.add(AnimalCategory.parse(part));
            }
            if (set.isEmpty()) {
                throw new InvalidTeamException("Select at least one animal category.");
            }
            return set;
        });
        out.println("Valid skills: " + Skill.validNames());
        Set<Skill> skills = prompt("Rescue skills, comma separated", text -> {
            Set<Skill> set = EnumSet.noneOf(Skill.class);
            for (String part : splitCommas(text)) {
                set.add(Skill.parse(part));
            }
            if (set.isEmpty()) {
                throw new InvalidTeamException("Select at least one skill.");
            }
            return set;
        });
        Set<Equipment> equipment = prompt("Equipment, comma separated (Enter for none)", Equipment::parseSet);
        int max = prompt("Maximum simultaneous incidents (1-5)",
                text -> InputParser.parseIntInRange(text, 1, 5, "Maximum incidents"));

        manager.registerTeam(new RescueTeam(id, members, categories, skills, equipment, max));
        persist();
        out.println("Team " + id + " registered.");
    }

    private void listTeams() {
        out.printf("%n%-5s %-12s %-8s %-24s %s%n", "ID", "Status", "Load", "Categories", "Members");
        for (RescueTeam t : manager.getTeams()) {
            out.printf("%-5s %-12s %-8s %-24s %s%n", t.getTeamId(), t.getStatus().getLabel(),
                    t.getWorkload() + "/" + t.getMaxIncidents(), t.getCategories().toString().toLowerCase(),
                    String.join(", ", t.getMembers()));
        }
    }

    private void searchTeams() throws WildlifeException {
        RescueIncident incident = manager.getIncident(prompt("Incident ID", text -> text));
        showMatches(incident);
    }

    private void assignTeam() throws WildlifeException {
        RescueIncident incident = manager.getIncident(prompt("Incident ID to assign", text -> text));
        if (!incident.isPending()) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId() + " is already "
                    + incident.getStatus().getLabel() + " and cannot be assigned again.");
        }
        showMatches(incident);
        String teamId = prompt("Team ID to assign", text -> text);
        manager.assignTeam(incident.getIncidentId(), teamId, coordinator);
        persist();
        out.println("Team " + teamId.trim().toUpperCase() + " assigned to " + incident.getIncidentId() + ".");
    }

    private void updateStatus() throws WildlifeException {
        String id = prompt("Incident ID", text -> text);
        IncidentStatus next = prompt("New status (in progress / completed)", IncidentStatus::parse);
        manager.updateStatus(id, next);
        persist();
        out.println("Status updated to " + next.getLabel() + ".");
    }

    private void toggleTeam() throws WildlifeException {
        String id = prompt("Team ID", text -> text);
        boolean available = prompt("Set team to (available / unavailable)", text -> {
            String t = text.trim().toLowerCase();
            if (t.equals("available")) {
                return true;
            }
            if (t.equals("unavailable")) {
                return false;
            }
            throw new InvalidTeamException("Enter 'available' or 'unavailable'.");
        });
        manager.setTeamAvailability(id, available);
        persist();
        out.println("Team " + id.trim().toUpperCase() + " is now " + (available ? "available" : "unavailable") + ".");
    }

    private void generateReport() {
        String report = manager.generateReport();
        out.println("\n" + report);
        try {
            fileManager.saveReport(dataDir.resolve(REPORT_FILE), report);
            out.println("Report saved to " + dataDir.resolve(REPORT_FILE));
        } catch (FileOperationException e) {
            out.println("ERROR: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ helpers

    private void showMatches(RescueIncident incident) {
        List<TeamMatch> matches = manager.findTeamsFor(incident);
        if (matches.isEmpty()) {
            out.println("No suitable team is available - " + incident.getIncidentId()
                    + " stays in " + incident.getStatus().getLabel() + ".");
        } else {
            out.println("Suitable teams for " + incident.getIncidentId() + " (best first):");
            for (TeamMatch match : matches) {
                out.println("  " + match);
            }
        }
        if (incident.isPending()) {
            for (Map.Entry<String, String> entry : manager.explainRejections(incident).entrySet()) {
                out.println("  not suitable: " + entry.getKey() + " - " + entry.getValue());
            }
        }
    }

    /** Asks until the validator accepts the answer. */
    private <T> T prompt(String message, Validator<T> validator) {
        while (true) {
            out.print(message + ": ");
            String line = in.nextLine();
            try {
                return validator.apply(line);
            } catch (WildlifeException e) {
                out.println("  ! " + e.getMessage() + " Please try again.");
            }
        }
    }

    private List<String> splitCommas(String text) {
        List<String> parts = new ArrayList<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                parts.add(part.trim());
            }
        }
        return parts;
    }

    private String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }

    /** Runs the concurrency demo on an isolated copy so data/*.csv is never overwritten. */
    private void runDemoIsolated() {
        IncidentManager demoManager = new IncidentManager();
        try {
            LoadResult<RescueTeam> teams = fileManager.loadTeams(dataDir.resolve(TEAM_FILE));
            for (RescueTeam team : teams.getItems()) {
                try {
                    demoManager.registerTeam(team);
                } catch (WildlifeException ignored) {
                }
            }
        } catch (WildlifeException ignored) {
        }
        try {
            LoadResult<RescueIncident> incidents = fileManager.loadIncidents(dataDir.resolve(INCIDENT_FILE));
            for (RescueIncident incident : incidents.getItems()) {
                try {
                    demoManager.addIncident(incident);
                } catch (WildlifeException ignored) {
                }
            }
        } catch (WildlifeException ignored) {
        }
        demoManager.reconcileAssignments();
        new DemoRunner(demoManager, out).run();
    }

    /** Saves incidents and teams so every change survives a restart. */
    private void persist() {
        try {
            fileManager.saveIncidents(dataDir.resolve(INCIDENT_FILE), manager.getAllIncidents());
            fileManager.saveTeams(dataDir.resolve(TEAM_FILE), manager.getTeams());
        } catch (FileOperationException e) {
            out.println("WARNING: data could not be saved - " + e.getMessage());
        }
    }
}
