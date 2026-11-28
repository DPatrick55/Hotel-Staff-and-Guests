
package hotelstaffandguests.guest;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "guests")
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName; //numele si prenumele sunt pastrate separat pentru cautare

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email", length = 254)
    private String email; //poate avea valoare NULL si nu am definit o constrangere UNIQUE

    @Column(name = "phone", nullable = false, length = 30)
    private String phone; //Numarul de contact este obligatoriu

    @Column(name = "active", nullable = false)
    private boolean active = true; //indica daca oaspetele este activ

    @Column(
            name = "created_at", //momentul inregistrarii
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant createdAt;

    public Guest() {
    }

    @PrePersist //completeaza automat cand este inregistrat oaspetele pentru a fi integrat in JPA
    public void beforeInsert() {
        if (createdAt == null) {
            createdAt = Instant.now(); //arata momentul de timp UTC
        }
    }

    public Long getId() {
        return id;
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

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
