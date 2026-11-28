package hotelstaffandguests.reservation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

@Repository
public interface ReservationRepository
        extends JpaRepository<Reservation, Long> {

    // C02 - Numarul rezervarilor care blocheaza camera.
    @Query(value = """
        SELECT COUNT(*)
        FROM reservations b
        WHERE b.room_id = :roomId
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
        """, nativeQuery = true)
    long countBlockingReservations(
            @Param("roomId") Long roomId,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("today") LocalDate today
    );

    // Filtrarea rezervarilor pentru personalul hotelului.
    @Query("""
        SELECT r
        FROM Reservation r
        WHERE (:roomId IS NULL OR r.room.id = :roomId)

          AND (:guestId IS NULL OR EXISTS (
              SELECT rg.id
              FROM ReservationGuest rg
              WHERE rg.reservation.id = r.id
                AND rg.guest.id = :guestId
          ))

          AND (:status IS NULL OR r.status = :status)

          AND (:fromDate IS NULL OR r.checkOut > :fromDate)

          AND (:toDate IS NULL OR r.checkIn < :toDate)
        """)
    Page<Reservation> findFiltered(
            @Param("roomId") Long roomId,
            @Param("guestId") Long guestId,
            @Param("status") Reservation.Status status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    // ==============================
    // PORTAL CLIENTI - GUEST
    // ==============================

    // Returneaza exclusiv rezervarile clientului titular.
    // Rezervarile recente sunt afisate primele.
    @Query("""
        SELECT r
        FROM Reservation r
        WHERE r.primaryGuest.id = :guestId
        ORDER BY r.checkIn DESC, r.id DESC
        """)
    Page<Reservation> findGuestReservations(
            @Param("guestId") Long guestId,
            Pageable pageable
    );

    // Cauta o rezervare individuala doar daca apartine
    // clientului titular.
    @Query("""
        SELECT r
        FROM Reservation r
        WHERE r.id = :reservationId
          AND r.primaryGuest.id = :guestId
        """)
    Optional<Reservation> findGuestReservationById(
            @Param("reservationId") Long reservationId,
            @Param("guestId") Long guestId
    );

    // ==============================
    // REZERVARI - REGULI EXISTENTE
    // ==============================

    long countByRoom_IdAndStatusAndIdNot(
            Long roomId,
            Reservation.Status status,
            Long reservationId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r WHERE r.id = :id")
    Optional<Reservation> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query(
            value = "SELECT COUNT(*) " +
                    "FROM reservations r " +
                    "WHERE r.room_id = :roomId " +
                    "AND r.id <> :reservationId " +
                    "AND r.status IN ('CONFIRMED', 'CHECKED_IN') " +
                    "AND ( " +
                    "    (r.check_in < :checkOut " +
                    "     AND r.check_out > :checkIn) " +
                    "    OR (r.status = 'CHECKED_IN' " +
                    "        AND r.check_out <= :today) " +
                    ")",
            nativeQuery = true
    )
    long countBlockingReservationsExcludingId(
            @Param("roomId") Long roomId,
            @Param("reservationId") Long reservationId,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("today") LocalDate today
    );

}