
package hotelstaffandguests.notification;

import hotelstaffandguests.account.UserAccount;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)  //un cont poate primi mai multe notificari
    @JoinColumn(
            name = "recipient_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_notifications_recipient"
            )
    )
    private UserAccount recipient;

    @Column(
            name = "type",
            nullable = false,
            length = 40
    )
    private String type;

    @Column(
            name = "entity_type",
            nullable = false,
            length = 30
    )
    private String entityType;

    @Column(
            name = "entity_id",
            nullable = false
    )
    private Long entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "payload_json",
            nullable = false,
            columnDefinition = "json"
    )
    private String payloadJson;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant createdAt;

    @Column(
            name = "read_at",
            columnDefinition = "TIMESTAMP"
    )
    private Instant readAt;

    public Notification() {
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

    public UserAccount getRecipient() {
        return recipient;
    }

    public void setRecipient(UserAccount recipient) {
        this.recipient = recipient;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getEntityType() {
        return entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }

    public Long getEntityId() {
        return entityId;
    }

    public void setEntityId(Long entityId) {
        this.entityId = entityId;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public void setPayloadJson(String payloadJson) {
        this.payloadJson = payloadJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public void setReadAt(Instant readAt) {
        this.readAt = readAt;
    }
}
