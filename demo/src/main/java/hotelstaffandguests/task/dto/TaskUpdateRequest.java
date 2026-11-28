
package hotelstaffandguests.task.dto;

import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.task.Task;

import java.time.Instant;

public class TaskUpdateRequest {

    private Long roomId;

    private String title;
    private String description;

    private Task.TaskType type;
    private Employee.Department department;
    private Task.Priority priority;

    private Instant dueAt;
    private Long expectedVersion;

    public TaskUpdateRequest() {
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Task.TaskType getType() {
        return type;
    }

    public void setType(Task.TaskType type) {
        this.type = type;
    }

    public Employee.Department getDepartment() {
        return department;
    }

    public void setDepartment(Employee.Department department) {
        this.department = department;
    }

    public Task.Priority getPriority() {
        return priority;
    }

    public void setPriority(Task.Priority priority) {
        this.priority = priority;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public void setDueAt(Instant dueAt) {
        this.dueAt = dueAt;
    }

    public Long getExpectedVersion() {
        return expectedVersion;
    }

    public void setExpectedVersion(Long expectedVersion) {
        this.expectedVersion = expectedVersion;
    }
}
