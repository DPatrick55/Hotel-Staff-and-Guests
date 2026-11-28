
package hotelstaffandguests.employee;

import hotelstaffandguests.hotel.Hotel;
import jakarta.persistence.*;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "employees",
        uniqueConstraints = {
                @UniqueConstraint(  //impedica folosirea aceluiasi mail pentru acelasi angajat
                        name = "uq_employees_hotel_email",
                        columnNames = {"hotel_id", "email"}
                )
        }
)
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false) //un hotel poate avea mai multi angajati (dar fiecare angajat lucreaza la acelasi hotel)
    @JoinColumn(
            name = "hotel_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_employees_hotel"
            )
    )
    private Hotel hotel;

    @Column(
            name = "first_name",
            nullable = false,
            length = 100
    )
    private String firstName;

    @Column(
            name = "last_name",
            nullable = false,
            length = 100
    )
    private String lastName;

    @Column(
            name = "email",
            nullable = false,
            length = 254
    )
    private String email;

    @Column(
            name = "phone",
            nullable = false,
            length = 30
    )
    private String phone;


    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "department",
            nullable = false,
            length = 25
    )
    private Department department;



    @Column(
            name = "active",
            nullable = false
    )
    private boolean active = true;

    public enum Department {
        FRONT_DESK,
        HOUSEKEEPING,
        MAINTENANCE,
        GUEST_SERVICES,
        MANAGEMENT
    }

    public Employee() {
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

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
