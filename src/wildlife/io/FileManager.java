package wildlife.io;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import wildlife.exception.DuplicateIncidentException;
import wildlife.exception.FileOperationException;
import wildlife.exception.InvalidCsvDataException;
import wildlife.exception.InvalidPriorityException;
import wildlife.exception.InvalidTeamException;
import wildlife.exception.WildlifeException;
import wildlife.model.Animal;
import wildlife.model.AnimalCategory;
import wildlife.model.Condition;
import wildlife.model.Equipment;
import wildlife.model.IncidentStatus;
import wildlife.model.PriorityLevel;
import wildlife.model.RescueIncident;
import wildlife.model.RescueTeam;
import wildlife.model.Skill;
import wildlife.model.TeamStatus;
import wildlife.service.PriorityCalculator;
import wildlife.util.AppLogger;
import wildlife.util.CsvUtil;
import wildlife.util.InputParser;

/**
 * Reads and writes incident, team and report files. Reading uses buffered
 * character streams; writing goes to a temporary file first and is then moved
 * over the target, so a failure half-way never corrupts an existing data file.
 */
public class FileManager {

    /** Column header of the incident CSV file. */
    public static final String INCIDENT_HEADER = "incidentId,animalType,condition,location,animalCount,"
            + "immediateDanger,specialRequirements,reporterContact,priorityScore,priorityLevel,status,"
            + "assignedTeamId,reportedAt";

    /** Column header of the team CSV file. */
    public static final String TEAM_HEADER = "teamId,members,categories,skills,equipment,status,maxIncidents";

    private static final int INCIDENT_COLUMNS = 13;
    private static final int TEAM_COLUMNS = 7;
    private static final Logger LOG = AppLogger.get(FileManager.class);

    // Loading CSV data

    /**
     * Loads rescue teams from a CSV file.
     *
     * @return valid teams plus an error message for each rejected row
     * @throws FileOperationException  if the file cannot be read
     * @throws InvalidCsvDataException if the header is missing or wrong
     */
    public LoadResult<RescueTeam> loadTeams(Path file) throws WildlifeException {
        List<String> lines = readLines(file);
        checkHeader(lines, TEAM_HEADER, file);
        LoadResult<RescueTeam> result = new LoadResult<>();
        Set<String> seen = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                RescueTeam team = parseTeam(CsvUtil.parseLine(lines.get(i)));
                if (!seen.add(team.getTeamId())) {
                    throw new InvalidTeamException("Duplicate team ID " + team.getTeamId() + ".");
                }
                result.addItem(team);
            } catch (WildlifeException | IllegalArgumentException e) {
                reject(result, file, i + 1, e);
            }
        }
        LOG.info("Loaded " + result.getItems().size() + " teams from " + file);
        return result;
    }

    /**
     * Loads incidents from a CSV file.
     *
     * @return valid incidents plus an error message for each rejected row
     * @throws FileOperationException  if the file cannot be read
     * @throws InvalidCsvDataException if the header is missing or wrong
     */
    public LoadResult<RescueIncident> loadIncidents(Path file) throws WildlifeException {
        List<String> lines = readLines(file);
        checkHeader(lines, INCIDENT_HEADER, file);
        LoadResult<RescueIncident> result = new LoadResult<>();
        Set<String> seen = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                RescueIncident incident = parseIncident(CsvUtil.parseLine(lines.get(i)));
                if (!seen.add(incident.getIncidentId())) {
                    throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId() + ".");
                }
                result.addItem(incident);
            } catch (WildlifeException | IllegalArgumentException e) {
                reject(result, file, i + 1, e);
            }
        }
        LOG.info("Loaded " + result.getItems().size() + " incidents from " + file);
        return result;
    }

    private void reject(LoadResult<?> result, Path file, int lineNumber, Exception e) {
        String message = "Line " + lineNumber + " of " + file.getFileName() + ": " + e.getMessage();
        result.addError(message);
        LOG.warning(message);
    }

    private List<String> readLines(Path file) throws FileOperationException {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            LOG.severe("Cannot read " + file + ": " + e);
            throw new FileOperationException("Cannot read file '" + file + "': " + e.getMessage(), e);
        }
        return lines;
    }

    private void checkHeader(List<String> lines, String expected, Path file) throws InvalidCsvDataException {
        if (lines.isEmpty()) {
            throw new InvalidCsvDataException("File '" + file.getFileName() + "' is empty.");
        }
        String first = lines.get(0).replace("﻿", "").trim();
        if (!first.equals(expected)) {
            throw new InvalidCsvDataException("File '" + file.getFileName() + "' has an unexpected header. Expected: "
                    + expected);
        }
    }

    private RescueTeam parseTeam(List<String> f) throws WildlifeException {
        if (f.size() != TEAM_COLUMNS) {
            throw new InvalidCsvDataException("Expected " + TEAM_COLUMNS + " columns but found " + f.size() + ".");
        }
        List<String> members = splitList(f.get(1));
        Set<AnimalCategory> categories = EnumSet.noneOf(AnimalCategory.class);
        for (String c : splitList(f.get(2))) {
            categories.add(AnimalCategory.parse(c));
        }
        Set<Skill> skills = EnumSet.noneOf(Skill.class);
        for (String s : splitList(f.get(3))) {
            skills.add(Skill.parse(s));
        }
        Set<Equipment> equipment = Equipment.parseSet(f.get(4));
        TeamStatus status = TeamStatus.parse(f.get(5));
        int max = InputParser.parseIntInRange(f.get(6), 1, 5, "Maximum simultaneous incidents");
        return new RescueTeam(f.get(0), members, categories, skills, equipment, status, max);
    }

    private RescueIncident parseIncident(List<String> f) throws WildlifeException {
        if (f.size() != INCIDENT_COLUMNS) {
            throw new InvalidCsvDataException("Expected " + INCIDENT_COLUMNS + " columns but found " + f.size() + ".");
        }
        String id = f.get(0).trim().toUpperCase();
        if (!id.matches("INC-\\d{4,}")) {
            throw new InvalidCsvDataException("Invalid incident ID '" + id + "' (expected INC-0001 format).");
        }
        AnimalCategory category = AnimalCategory.parse(f.get(1));
        Condition condition = Condition.parse(f.get(2));
        int count = InputParser.parsePositiveInt(f.get(4), "Number of animals");
        boolean danger = InputParser.parseYesNo(f.get(5));
        Set<Equipment> requirements = Equipment.parseSet(f.get(6));

        int score;
        try {
            score = Integer.parseInt(f.get(8).trim());
        } catch (NumberFormatException e) {
            throw new InvalidPriorityException("Priority score '" + f.get(8).trim() + "' is not a number.", e);
        }
        PriorityLevel level = PriorityLevel.parse(f.get(9));
        Animal animal = Animal.create(category, condition, count);
        int expectedScore = new PriorityCalculator().calculateScore(animal, danger, f.get(3));
        if (score < 0 || score > 100 || PriorityCalculator.classify(score) != level || score != expectedScore) {
            throw new InvalidPriorityException("Priority score " + score + " does not match calculated score "
                    + expectedScore + " or level " + level + ".");
        }

        IncidentStatus status;
        try {
            status = IncidentStatus.parse(f.get(10));
        } catch (WildlifeException e) {
            throw new InvalidCsvDataException(e.getMessage(), e);
        }
        String teamId = f.get(11).trim().isEmpty() ? null : f.get(11).trim().toUpperCase();
        if (status.isActive() && teamId == null) {
            throw new InvalidCsvDataException("Status " + status.getLabel() + " requires an assigned team.");
        }
        if (status == IncidentStatus.PENDING_ASSIGNMENT && teamId != null) {
            throw new InvalidCsvDataException("A pending incident must not have an assigned team.");
        }
        LocalDateTime reportedAt;
        try {
            reportedAt = LocalDateTime.parse(f.get(12).trim());
        } catch (DateTimeParseException e) {
            throw new InvalidCsvDataException("Invalid date/time '" + f.get(12).trim() + "'.", e);
        }
        return new RescueIncident(id, Animal.create(category, condition, count), f.get(3), danger,
                requirements, f.get(7), score, level, status, teamId, reportedAt);
    }

    private List<String> splitList(String text) {
        List<String> result = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }
        return result;
    }

    // Saving CSV and report files

    /**
     * Saves all incidents (new reports, assignments and status changes).
     *
     * @throws FileOperationException if the file cannot be written
     */
    public synchronized void saveIncidents(Path file, Collection<RescueIncident> incidents)
            throws FileOperationException {
        List<String> lines = new ArrayList<>();
        lines.add(INCIDENT_HEADER);
        List<RescueIncident> sorted = new ArrayList<>(incidents);
        sorted.sort((a, b) -> a.getIncidentId().compareTo(b.getIncidentId()));
        for (RescueIncident i : sorted) {
            lines.add(CsvUtil.join(i.getIncidentId(), i.getAnimal().getCategory().name(),
                    i.getAnimal().getCondition().name(), i.getLocation(), String.valueOf(i.getAnimal().getCount()),
                    i.hasImmediateDanger() ? "YES" : "NO", Equipment.join(i.getSpecialRequirements(), ";"),
                    i.getReporterContact(), String.valueOf(i.getPriorityScore()), i.getPriorityLevel().name(),
                    i.getStatus().name(), i.getAssignedTeamId() == null ? "" : i.getAssignedTeamId(),
                    i.getReportedAt().toString()));
        }
        writeAtomically(file, lines);
    }

    /**
     * Saves all teams.
     *
     * @throws FileOperationException if the file cannot be written
     */
    public synchronized void saveTeams(Path file, Collection<RescueTeam> teams) throws FileOperationException {
        List<String> lines = new ArrayList<>();
        lines.add(TEAM_HEADER);
        List<RescueTeam> sorted = new ArrayList<>(teams);
        sorted.sort((a, b) -> a.getTeamId().compareTo(b.getTeamId()));
        for (RescueTeam t : sorted) {
            lines.add(CsvUtil.join(t.getTeamId(), String.join(";", t.getMembers()),
                    joinNames(t.getCategories().toArray()), joinNames(t.getSkills().toArray()),
                    Equipment.join(t.getEquipment(), ";"), t.getStatus().name(),
                    String.valueOf(t.getMaxIncidents())));
        }
        writeAtomically(file, lines);
    }

    /**
     * Saves report text to a file.
     *
     * @throws FileOperationException if the file cannot be written
     */
    public synchronized void saveReport(Path file, String reportText) throws FileOperationException {
        writeAtomically(file, Arrays.asList(reportText.split("\\R", -1)));
    }

    private String joinNames(Object[] enumValues) {
        List<String> names = new ArrayList<>();
        for (Object value : enumValues) {
            names.add(((Enum<?>) value).name());
        }
        return String.join(";", names);
    }

    /** Writes to a temporary file and moves it over the target. */
    private void writeAtomically(Path target, List<String> lines) throws FileOperationException {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.newLine();
                }
            }
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            LOG.info("Saved " + target);
        } catch (IOException e) {
            LOG.severe("Cannot write " + target + ": " + e);
            throw new FileOperationException("Cannot write file '" + target + "': " + e.getMessage(), e);
        }
    }
}
