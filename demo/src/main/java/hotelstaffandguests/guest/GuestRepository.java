
package hotelstaffandguests.guest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface GuestRepository
        extends JpaRepository<Guest, Long> {

    // Filtrare optionala dupa nume si stare activa.
    @Query("""
            SELECT g
            FROM Guest g
            WHERE (:lastName IS NULL OR g.lastName = :lastName)
              AND (:active IS NULL OR g.active = :active)
            """)
    Page<Guest> findFiltered(
            @Param("lastName") String lastName,
            @Param("active") Boolean active,
            Pageable pageable
    );
}
