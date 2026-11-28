
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;
import jakarta.persistence.*;
import org.hibernate.annotations.Check;

import java.math.BigDecimal;

@Entity
@Table(
        name = "room_types",
        uniqueConstraints = {
                @UniqueConstraint( //impiedica duplicare numelui unui tip in acelasi hotel
                        name = "uq_room_types_hotel_name",
                        columnNames = {"hotel_id", "name"}
                )
        }
)
@Check(constraints = "capacity > 0 AND base_rate >= 0")
public class RoomType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false) //mai multe tipuri de camere la un singur hotel
    @JoinColumn(   //creeaza coloana care face legatura cu tabelul hotels
            name = "hotel_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_room_types_hotel"
            )
    )
    private Hotel hotel;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false)
    private Integer capacity;

    @Column(
            name = "base_rate",
            nullable = false,
            precision = 10,
            scale = 2
    )
    private BigDecimal baseRate;

    public RoomType() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Hotel getHotel() {
        return hotel;
    }

    public void setHotel(Hotel hotel) {
        this.hotel = hotel;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public void setCapacity(Integer capacity) {
        this.capacity = capacity;
    }

    public BigDecimal getBaseRate() {
        return baseRate;
    }

    public void setBaseRate(BigDecimal baseRate) {
        this.baseRate = baseRate;
    }
}
