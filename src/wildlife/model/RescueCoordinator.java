package wildlife.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
/**
 * The staff member who reviews incidents and assigns teams. The coordinator
 * keeps an audit trail of the assignments made during the session.
 */
public class RescueCoordinator {

    private final String coordinatorId;
    private final String name;
    private final List<String> assignmentLog = new ArrayList<>();
    /**
     * @param coordinatorId identifier such as "C01"
     * @param name          display name
     */
    public RescueCoordinator(String coordinatorId, String name) {
        this.coordinatorId = coordinatorId;
        this.name = name;
    }
    /** Records that this coordinator assigned a team to an incident. */
    public synchronized void recordAssignment(String incidentId, String teamId) {
        assignmentLog.add(incidentId + " -> " + teamId);
    }
    /** @return a read-only copy of the audit trail */
    public synchronized List<String> getAssignmentLog() {
        return Collections.unmodifiableList(new ArrayList<>(assignmentLog));
    }

    public String getCoordinatorId() {
        return coordinatorId;
    }

    public String getName() {
        return name;
    }

    @Override
    public String toString() {
        return name + " (" + coordinatorId + ")";
    }
}
