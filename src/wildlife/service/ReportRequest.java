package wildlife.service;

public record ReportRequest(String animalType, String condition, String location, String animalCount,
                            String immediateDanger, String specialRequirements, String reporterContact) {
}
