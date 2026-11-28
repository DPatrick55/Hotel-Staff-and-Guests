
package hotelstaffandguests.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "bootstrap.enabled=false")
@Transactional(readOnly = true)
class ReservationRepositoryOverlapTest {

    @Autowired
    private ReservationRepository reservationRepository;

    @Test
    void verifiesReservationOverlapQueries() {

        LocalDate today =
                LocalDate.now(ZoneId.of("Europe/Bucharest"));

        // Verificam intervalul ocupat.
        long overlapping =
                reservationRepository.countBlockingReservations(
                        1L,
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 2),
                        today
                );

        assertEquals(1L, overlapping);

        // Verificam intervalul liber.
        long available =
                reservationRepository.countBlockingReservations(
                        1L,
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 5),
                        today
                );

        assertEquals(0L, available);

        // Excludem propria rezervare.
        long excludingCurrent =
                reservationRepository
                        .countBlockingReservationsExcludingId(
                                1L,
                                1L,
                                LocalDate.of(2026, 12, 1),
                                LocalDate.of(2026, 12, 2),
                                today
                        );

        assertEquals(0L, excludingCurrent);
    }
}
