package hotelstaffandguests.reservation;

import hotelstaffandguests.room.RoomAvailabilityController;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/guest/reservations")
@PreAuthorize("hasRole('GUEST')")
public class GuestAvailabilityController {

    private final RoomAvailabilityController availability;
    private final GuestReservationService guestService;

    public GuestAvailabilityController(
            RoomAvailabilityController availability,
            GuestReservationService guestService) {

        this.availability = availability;
        this.guestService = guestService;
    }

    @GetMapping("/availability")
    public List<Map<String, Object>> findAvailableRooms(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate checkIn,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate checkOut,

            @RequestParam int adultCount,

            @RequestParam(required = false)
            List<Integer> childAges) {

        guestService.validateBookingAccess();

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        long nights = ChronoUnit.DAYS.between(
                checkIn, checkOut
        );

        if (checkIn.isBefore(today)
                || nights < 1 || nights > 365) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Perioada sejurului este invalida."
            );
        }

        List<Integer> ages = childAges == null
                ? List.of() : childAges;

        if (adultCount < 1 || adultCount > 10
                || ages.size() > 9
                || adultCount + ages.size() > 10) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul de oaspeti este invalid."
            );
        }

        for (Integer age : ages) {

            if (age == null || age < 0 || age > 17) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Varsta copilului este invalida."
                );
            }
        }

        return availability.findAvailableRooms(
                checkIn,
                checkOut,
                adultCount + ages.size(),
                adultCount,
                ages,
                null
        );
    }
}
