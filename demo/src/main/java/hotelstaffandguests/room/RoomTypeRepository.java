
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomTypeRepository
        extends JpaRepository<RoomType, Long> {

    // Verifica numele unic in cadrul hotelului.
    boolean existsByHotelAndName(
            Hotel hotel,
            String name
    );

    // Listare paginata cu filtre optionale.
    @Query("""
            SELECT rt
            FROM RoomType rt
            WHERE (:name IS NULL OR rt.name = :name)
              AND (:capacity IS NULL OR rt.capacity = :capacity)
            """)
    Page<RoomType> findFiltered(
            @Param("name") String name,
            @Param("capacity") Integer capacity,
            Pageable pageable
    );
}
