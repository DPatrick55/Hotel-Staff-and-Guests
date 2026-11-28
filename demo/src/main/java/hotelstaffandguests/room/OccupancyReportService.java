
package hotelstaffandguests.room;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OccupancyReportService {

    private final RoomRepository roomRepository;

    public OccupancyReportService(
            RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOccupancy(
            Long hotelId,
            LocalDate date) {

        // 1. Verificam parametrii obligatorii.
        if (hotelId == null || hotelId <= 0 || date == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Hotelul si data sunt obligatorii."
            );
        }

        // 2. Folosim data locala a hotelului.
        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        // Raportul este disponibil doar pentru
        // data curenta sau pentru viitor.
        if (date.isBefore(today)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Data raportului nu poate fi in trecut."
            );
        }

        // 3. Executam interogarea Q02.
        List<Object[]> results =
                roomRepository.calculateOccupancy(
                        hotelId,
                        date,
                        today
                );

        if (results.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Hotelul nu exista."
            );
        }

        // 4. Extragem valorile calculate de MySQL.
        Object[] row = results.get(0);

        Long resultHotelId =
                ((Number) row[0]).longValue();

        Long activeRooms =
                ((Number) row[1]).longValue();

        Long bookedRooms =
                ((Number) row[2]).longValue();

        BigDecimal occupancyPercent =
                BigDecimal.valueOf(
                        ((Number) row[3]).doubleValue()
                ).setScale(2, RoundingMode.HALF_UP);

        // 5. Calculam camerele nerervate.
        Long availableRooms =
                activeRooms - bookedRooms;

        // 6. Construim raspunsul JSON.
        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("hotelId", resultHotelId);
        response.put("date", date.toString());
        response.put("activeRooms", activeRooms);
        response.put("bookedRooms", bookedRooms);
        response.put("availableRooms", availableRooms);
        response.put("occupancyPercent", occupancyPercent);
        response.put("noActiveRooms", activeRooms == 0);

        return response;
    }
}
