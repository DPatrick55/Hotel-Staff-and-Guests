
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;
import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table( //creeaza asocierea cu tabelul rooms
        name = "rooms",
        uniqueConstraints = {
                @UniqueConstraint( //2 camere nu pot avea acelasi numar
                        name = "uq_rooms_hotel_number",
                        columnNames = {"hotel_id", "number"}
                )
        }
)
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false) //fiecare camera apartine unui hotel
    @JoinColumn(
            name = "hotel_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_rooms_hotel"
            )
    )
    private Hotel hotel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false) //fiecare camera apartine unui tip de camere
    @JoinColumn(
            name = "room_type_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_rooms_room_type"
            )
    )
    private RoomType roomType;

    @Column(nullable = false, length = 15)
    private String number;

    @Column(nullable = false)
    private Integer floor;


    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "operational_status",
            nullable = false,
            length = 20
    )
    private OperationalStatus operationalStatus;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "cleaning_status",
            nullable = false,
            length = 20
    )
    private CleaningStatus cleaningStatus;


    @Version //aici hibernate foloseste o versiune pentru a identifica modificarile concurente
    @Column(nullable = false)
    private Long version;

    public enum OperationalStatus {
        ACTIVE,
        MAINTENANCE,
        RETIRED
    }

    public enum CleaningStatus {
        CLEAN,
        DIRTY,
        CLEANING
    }

    public Room() {
    }

    public Long getId() {
        return id;
    }

    public Hotel getHotel() {
        return hotel;
    }

    public void setHotel(Hotel hotel) {
        this.hotel = hotel;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public Integer getFloor() {
        return floor;
    }

    public void setFloor(Integer floor) {
        this.floor = floor;
    }

    public OperationalStatus getOperationalStatus() {
        return operationalStatus;
    }

    public void setOperationalStatus(
            OperationalStatus operationalStatus) {
        this.operationalStatus = operationalStatus;
    }

    public CleaningStatus getCleaningStatus() {
        return cleaningStatus;
    }

    public void setCleaningStatus(
            CleaningStatus cleaningStatus) {
        this.cleaningStatus = cleaningStatus;
    }

    public Long getVersion() {
        return version;
    }
}
