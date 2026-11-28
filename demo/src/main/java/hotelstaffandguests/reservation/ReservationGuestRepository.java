
package hotelstaffandguests.reservation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReservationGuestRepository
        extends JpaRepository<ReservationGuest, Long> {

    // Gaseste oaspetii asociati unei rezervari.
    List<ReservationGuest> findByReservation_Id(Long reservationId);
}
