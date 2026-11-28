package hotelstaffandguests.account;

import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.guest.Guest;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "user_accounts",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_user_accounts_username",
                        columnNames = {"username"}
                )
        }
)
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Asocierea pentru conturile angajatilor.
    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(
            name = "employee_id",
            nullable = true,
            unique = true,
            foreignKey = @ForeignKey(
                    name = "fk_user_accounts_employee"
            )
    )
    private Employee employee;

    // Asocierea pentru conturile clientilor hotelului.
    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(
            name = "guest_id",
            nullable = true,
            unique = true,
            foreignKey = @ForeignKey(
                    name = "fk_user_accounts_guest"
            )
    )
    private Guest guest;

    @Column(
            name = "username",
            nullable = false,
            length = 80
    )
    private String username;

    @Column(
            name = "password",
            nullable = false,
            length = 255
    )
    private String password;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "role",
            nullable = false,
            length = 20
    )
    private Role role;

    @Column(
            name = "active",
            nullable = false
    )
    private boolean active = true;

    public enum Role {
        ADMIN,
        RECEPTIONIST,
        STAFF,
        GUEST
    }

    public UserAccount() {
    }

    public Long getId() {
        return id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public Guest getGuest() {
        return guest;
    }

    public void setGuest(Guest guest) {
        this.guest = guest;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    // Verificam daca este un cont de client.
    public boolean isGuestAccount() {
        return role == Role.GUEST;
    }

    // Verificam daca titularul contului este activ
    // si daca asocierea corespunde rolului.
    public boolean hasActiveOwner() {

        if (role == null) {
            return false;
        }

        if (role == Role.GUEST) {
            return employee == null
                    && guest != null
                    && guest.isActive();
        }

        return guest == null
                && employee != null
                && employee.isActive();
    }

    // Verificam daca utilizatorul se poate autentifica.
    public boolean canAuthenticate() {
        return active && hasActiveOwner();
    }
}