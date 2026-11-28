
package hotelstaffandguests.task;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.ai.AiInteraction;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.reservation.Reservation;
import hotelstaffandguests.room.Room;

import jakarta.persistence.*;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "room_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_tasks_room")
    )
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "assigned_to",
            foreignKey = @ForeignKey(name = "fk_tasks_assigned_to")
    )
    private Employee assignedTo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "created_by",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_tasks_created_by")
    )
    private UserAccount createdBy;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "source_reservation_id",
            unique = true,
            foreignKey = @ForeignKey(name = "fk_tasks_source_reservation")
    )
    private Reservation sourceReservation;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "ai_interaction_id",
            unique = true,
            foreignKey = @ForeignKey(name = "fk_tasks_ai_interaction")
    )
    private AiInteraction aiInteraction;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(
            name = "description",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String description;


    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "type",
            nullable = false,
            length = 25
    )
    private TaskType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "department",
            nullable = false,
            length = 25
    )
    private Employee.Department department;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "priority",
            nullable = false,
            length = 20
    )
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private Status status;


    @Column(
            name = "due_at",
            nullable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant dueAt;

    @Column(
            name = "completed_at",
            columnDefinition = "TIMESTAMP"
    )
    private Instant completedAt;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public enum TaskType {
        CLEANING,
        MAINTENANCE,
        GUEST_SERVICE
    }

    public enum Priority {
        LOW,
        NORMAL,
        HIGH
    }

    public enum Status {
        OPEN,
        IN_PROGRESS,
        DONE,
        CANCELLED
    }

    public Task() {
    }

    @PrePersist
    public void beforeInsert() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public Employee getAssignedTo() {
        return assignedTo;
    }

    public void setAssignedTo(Employee assignedTo) {
        this.assignedTo = assignedTo;
    }

    public UserAccount getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UserAccount createdBy) {
        this.createdBy = createdBy;
    }

    public Reservation getSourceReservation() {
        return sourceReservation;
    }

    public void setSourceReservation(Reservation sourceReservation) {
        this.sourceReservation = sourceReservation;
    }

    public AiInteraction getAiInteraction() {
        return aiInteraction;
    }

    public void setAiInteraction(AiInteraction aiInteraction) {
        this.aiInteraction = aiInteraction;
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

    public TaskType getType() {
        return type;
    }

    public void setType(TaskType type) {
        this.type = type;
    }

    public Employee.Department getDepartment() {
        return department;
    }

    public void setDepartment(Employee.Department department) {
        this.department = department;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public void setDueAt(Instant dueAt) {
        this.dueAt = dueAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getVersion() {
        return version;
    }
}
