
package hotelstaffandguests.room;

import hotelstaffandguests.room.dto.AvailableRoomProjection;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class RoomAvailabilityService {

    private final RoomRepository roomRepository;

    public RoomAvailabilityService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    // Cauta camerele disponibile pentru un interval.
    public List<AvailableRoomProjection> findAvailableRooms(
            Long hotelId,
            LocalDate checkIn,
            LocalDate checkOut,
            int guestCount
    ) {

        // Verificam datele obligatorii.
        if (hotelId == null
                || checkIn == null
                || checkOut == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele pentru cautare sunt obligatorii."
            );
        }

        // Data plecarii trebuie sa fie dupa data sosirii.
        if (!checkIn.isBefore(checkOut)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Data plecarii trebuie sa fie dupa data sosirii."
            );
        }

        // Trebuie sa existe cel putin un oaspete.
        if (guestCount <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul de oaspeti trebuie sa fie pozitiv."
            );
        }

        // Data de azi, in fusul orar implicit al hotelului.
        ZoneId hotelZone = ZoneId.of("Europe/Bucharest");
        LocalDate today = LocalDate.now(hotelZone);

        // Executam interogarea SQL Q01.
        List<AvailableRoomProjection> rooms =
                roomRepository.findAvailableRooms(
                        hotelId,
                        guestCount,
                        checkIn,
                        checkOut,
                        today
                );

        return rooms;
    }
}
