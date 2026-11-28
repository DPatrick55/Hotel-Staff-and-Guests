
package hotelstaffandguests.task.dto;

public class TaskAssignRequest {

    // Angajatul caruia ii atribuim sarcina.
    private Long employeeId;

    // Versiunea asteptata pentru evitarea conflictelor.
    private Long expectedVersion;

    public TaskAssignRequest() {
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public Long getExpectedVersion() {
        return expectedVersion;
    }

    public void setExpectedVersion(Long expectedVersion) {
        this.expectedVersion = expectedVersion;
    }
}
