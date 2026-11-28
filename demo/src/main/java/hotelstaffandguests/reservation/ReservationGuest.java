package hotelstaffandguests.reservation;

import hotelstaffandguests.guest.Guest;
import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(
        name = "reservation_guests",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_reservation_guests_reservation_guest",
                        columnNames = {"reservation_id", "guest_id"}
                )
        }
)
public class ReservationGuest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "reservation_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_reservation_guests_reservation"
            )
    )
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "guest_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_reservation_guests_guest"
            )
    )
    private Guest guest;

    // ==============================
    // CLASIFICAREA OASPETELUI
    // ==============================

    public enum ParticipantType {

        UNCLASSIFIED,

        ADULT,

        CHILD
    }

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "participant_type",
            nullable = false,
            length = 20
    )
    private ParticipantType participantType =
            ParticipantType.UNCLASSIFIED;

    // Varsta copilului la momentul sejurului.
    @Column(name = "child_age")
    private Integer childAge;

    // ==============================
    // DATA INREGISTRARII
    // ==============================

    @Column(
            name = "registered_at",
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant registeredAt;

    public ReservationGuest() {
    }

    @PrePersist
    public void beforeInsert() {

        if (registeredAt == null) {

            registeredAt = Instant.now();
        }
    }

    // ==============================
    // GETTERE SI SETTERE
    // ==============================

    public Long getId() {
        return id;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public void setReservation(Reservation reservation) {
        this.reservation = reservation;
    }

    public Guest getGuest() {
        return guest;
    }

    public void setGuest(Guest guest) {
        this.guest = guest;
    }

    public Instant getRegisteredAt() {
        return registeredAt;
    }

    public ParticipantType getParticipantType() {
        return participantType;
    }

    public Integer getChildAge() {
        return childAge;
    }

    // ==============================
    // CLASIFICARE ADULT
    // ==============================

    public void classifyAsAdult() {

        this.participantType =
                ParticipantType.ADULT;

        this.childAge = null;
    }

    // ==============================
    // CLASIFICARE COPIL
    // ==============================

    public void classifyAsChild(Integer age) {

        if (age == null || age < 0 || age > 17) {

            throw new IllegalArgumentException(
                    "Varsta copilului trebuie sa fie intre 0 si 17 ani."
            );
        }

        this.participantType =
                ParticipantType.CHILD;

        this.childAge = age;
    }

    // ==============================
    // CLASIFICARE NECUNOSCUTA
    // ==============================

    public void clearClassification() {

        this.participantType =
                ParticipantType.UNCLASSIFIED;

        this.childAge = null;
    }

    public boolean isAdult() {

        return participantType ==
                ParticipantType.ADULT;
    }

    public boolean isChild() {

        return participantType ==
                ParticipantType.CHILD;
    }
}