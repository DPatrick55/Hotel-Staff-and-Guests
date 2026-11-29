package hotelstaffandguests.reservation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record GuestReservationResponse(

        Long id,

        String hotelName,

        String roomNumber,

        String roomType,

        LocalDate checkIn,

        LocalDate checkOut,

        Integer guestCount,

        long nights,

        BigDecimal nightlyRate,

        BigDecimal totalAmount,

        Reservation.Status status,

        Instant checkedInAt,

        Instant checkedOutAt,

        Instant createdAt,

        Long version

) {
}