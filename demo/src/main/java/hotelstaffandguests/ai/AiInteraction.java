
package hotelstaffandguests.ai;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.room.Room;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;



@Entity
@Table(name = "ai_interactions")
public class AiInteraction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "requested_by",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_ai_interactions_requested_by"
            )
    )
    private UserAccount requestedBy; //indica angajatul autentificat, prin contul sau din user_accounts, care a cerut sugestia AI

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "room_id", //indica acea camera pentru care se face cererea
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_ai_interactions_room"
            )
    )
    private Room room;

    @Column(
            name = "input_text", //pastreaza textul trimis catre AI fara date personale inutile
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String inputText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "suggestion_json", //pastreaza raspunsul structurat in format JSON
            columnDefinition = "json"
    )
    private String suggestionJson;

    @Column(
            name = "model", //identifica modelul AI efectiv care a fost utilizat
            nullable = false,
            length = 100
    )
    private String model;


    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private Status status = Status.PENDING;


    @Column(
            name = "created_at", //inregistreaza momentul crearii interactiunii
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant createdAt;

    public enum Status {
        PENDING,
        READY,
        FAILED,
        USED
    }

    public AiInteraction() {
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

    public UserAccount getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(UserAccount requestedBy) {
        this.requestedBy = requestedBy;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public String getInputText() {
        return inputText;
    }

    public void setInputText(String inputText) {
        this.inputText = inputText;
    }

    public String getSuggestionJson() {
        return suggestionJson;
    }

    public void setSuggestionJson(String suggestionJson) {
        this.suggestionJson = suggestionJson;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
