
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import hotelstaffandguests.room.dto.AvailableRoomProjection;
import java.time.LocalDate;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;


@Repository
public interface RoomRepository
        extends JpaRepository<Room, Long> {

    // Verifica daca numarul camerei exista deja in hotel.
    boolean existsByHotelAndNumber(
            Hotel hotel,
            String number
    );

    // Listeaza camerele cu filtre optionale si paginare.
    @Query("""
            SELECT r
            FROM Room r
            WHERE (:number IS NULL OR r.number = :number)
              AND (:roomTypeId IS NULL
                   OR r.roomType.id = :roomTypeId)
              AND (:operationalStatus IS NULL
                   OR r.operationalStatus = :operationalStatus)
            """)
    Page<Room> findFiltered(
            @Param("number") String number,
            @Param("roomTypeId") Long roomTypeId,
            @Param("operationalStatus")
            Room.OperationalStatus operationalStatus,
            Pageable pageable
    );

    // Q01 - Cauta camere disponibile pentru un interval de cazare.
    @Query(value = """
        SELECT
            r.id AS id,
            r.number AS number,
            rt.name AS roomTypeName,
            rt.base_rate AS baseRate
        FROM rooms r
        JOIN room_types rt
            ON rt.id = r.room_type_id
        WHERE r.hotel_id = :hotelId
          AND r.operational_status = 'ACTIVE'
          AND rt.capacity >= :guestCount
          AND NOT EXISTS (
              SELECT 1
              FROM reservations b
              WHERE b.room_id = r.id
                AND b.status IN ('CONFIRMED', 'CHECKED_IN')
                AND (
                    (
                        b.check_in < :checkOut
                        AND b.check_out > :checkIn
                    )
                    OR (
                        b.status = 'CHECKED_IN'
                        AND b.check_out <= :today
                    )
                )
          )
        ORDER BY r.number
        """, nativeQuery = true)
    List<AvailableRoomProjection> findAvailableRooms(
            @Param("hotelId") Long hotelId,
            @Param("guestCount") int guestCount,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("today") LocalDate today
    );

    // C02 - Blocheaza camera pentru crearea unei rezervari.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r
        FROM Room r
        WHERE r.id = :roomId
        """)
    Optional<Room> findByIdForUpdate(
            @Param("roomId") Long roomId
    );

    @Query(value =
            "SELECT h.id AS hotel_id, " +
                    "COUNT(DISTINCT r.id) AS active_rooms, " +
                    "COUNT(DISTINCT b.room_id) AS booked_rooms, " +
                    "COALESCE(ROUND(100.0 * " +
                    "COUNT(DISTINCT b.room_id) / " +
                    "NULLIF(COUNT(DISTINCT r.id), 0), 2), 0) " +
                    "AS occupancy_percent " +
                    "FROM hotels h " +
                    "LEFT JOIN rooms r ON r.hotel_id = h.id " +
                    "AND r.operational_status = 'ACTIVE' " +
                    "LEFT JOIN reservations b ON b.room_id = r.id " +
                    "AND b.status IN ('CONFIRMED', 'CHECKED_IN') " +
                    "AND ((b.check_in <= :day AND b.check_out > :day) " +
                    "OR (b.status = 'CHECKED_IN' " +
                    "AND b.check_out <= :today)) " +
                    "WHERE h.id = :hotelId " +
                    "GROUP BY h.id",
            nativeQuery = true)
    List<Object[]> calculateOccupancy(
            @Param("hotelId") Long hotelId,
            @Param("day") LocalDate day,
            @Param("today") LocalDate today
    );

}
