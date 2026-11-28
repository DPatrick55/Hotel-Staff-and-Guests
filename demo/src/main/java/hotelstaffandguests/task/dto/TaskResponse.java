
package hotelstaffandguests.task.dto;

import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.task.Task;

import java.time.Instant;

public class TaskResponse {

    private Long id;
    private Long roomId;
    private Long assignedToId;
    private Long createdById;
    private Long sourceReservationId;
    private Long aiInteractionId;

    private String title;
    private String description;

    private Task.TaskType type;
    private Employee.Department department;
    private Task.Priority priority;
    private Task.Status status;

    private Instant dueAt;
    private Instant completedAt;
    private Instant createdAt;

    private Long version;

    public TaskResponse() {
    }

    // Transforma o sarcina intr-un raspuns pentru API.
    public static TaskResponse from(Task task) {

        TaskResponse response = new TaskResponse();

        response.id = task.getId();
        response.roomId = task.getRoom().getId();
        response.createdById = task.getCreatedBy().getId();

        // Angajatul responsabil este optional.
        if (task.getAssignedTo() != null) {
            response.assignedToId = task.getAssignedTo().getId();
        } else {
            response.assignedToId = null;
        }

        // Rezervarea sursa este optionala.
        if (task.getSourceReservation() != null) {
            response.sourceReservationId =
                    task.getSourceReservation().getId();
        } else {
            response.sourceReservationId = null;
        }

        // Interactiunea AI este optionala.
        if (task.getAiInteraction() != null) {
            response.aiInteractionId =
                    task.getAiInteraction().getId();
        } else {
            response.aiInteractionId = null;
        }

        response.title = task.getTitle();
        response.description = task.getDescription();

        response.type = task.getType();
        response.department = task.getDepartment();
        response.priority = task.getPriority();
        response.status = task.getStatus();

        response.dueAt = task.getDueAt();
        response.completedAt = task.getCompletedAt();
        response.createdAt = task.getCreatedAt();

        response.version = task.getVersion();

        return response;
    }

    public Long getId() {
        return id;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getAssignedToId() {
        return assignedToId;
    }

    public Long getCreatedById() {
        return createdById;
    }

    public Long getSourceReservationId() {
        return sourceReservationId;
    }

    public Long getAiInteractionId() {
        return aiInteractionId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Task.TaskType getType() {
        return type;
    }

    public Employee.Department getDepartment() {
        return department;
    }

    public Task.Priority getPriority() {
        return priority;
    }

    public Task.Status getStatus() {
        return status;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getVersion() {
        return version;
    }
}
