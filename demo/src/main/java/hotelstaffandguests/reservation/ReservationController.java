
package hotelstaffandguests.reservation;

import hotelstaffandguests.reservation.dto.ReservationCreateRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PutMapping;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService) {

        this.reservationService = reservationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> create(
            @RequestBody ReservationCreateRequest request) {

        Reservation reservation =
                reservationService.create(request);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", reservation.getId());
        response.put("status", reservation.getStatus().name());
        response.put("version", reservation.getVersion());

        response.put("roomId", reservation.getRoom().getId());
        response.put("primaryGuestId",
                reservation.getPrimaryGuest().getId());
        response.put("guestIds", request.getGuestIds());
        response.put("guestCount", reservation.getGuestCount());

        response.put("checkIn", reservation.getCheckIn());
        response.put("checkOut", reservation.getCheckOut());

        response.put("nightlyRate", reservation.getNightlyRate());
        response.put("totalAmount", reservation.getTotalAmount());

        URI location = URI.create(
                "/api/v1/reservations/" + reservation.getId()
        );

        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> getById(
            @PathVariable Long id) {

        Map<String, Object> reservation =
                reservationService.getById(id);

        return ResponseEntity.ok(reservation);
    }


    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> getAll(

            @RequestParam(required = false) Long roomId,

            @RequestParam(required = false) Long guestId,

            @RequestParam(required = false)
            Reservation.Status status,

            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "20") int size) {

        Map<String, Object> reservations =
                reservationService.getAll(
                        roomId,
                        guestId,
                        status,
                        fromDate,
                        toDate,
                        page,
                        size
                );

        return ResponseEntity.ok(reservations);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> cancel(
            @PathVariable Long id,
            @RequestBody Map<String, Long> request) {

        // 1. Citim versiunea trimisa de client.
        Long expectedVersion = request.get("expectedVersion");

        // 2. Anulam rezervarea.
        reservationService.cancel(id, expectedVersion);

        // 3. Citim rezervarea actualizata.
        Map<String, Object> response =
                reservationService.getById(id);

        // 4. Returnam rezervarea anulata.
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/check-in")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> checkIn(
            @PathVariable Long id,
            @RequestBody Map<String, Long> request) {

        // 1. Citim versiunea rezervarii.
        Long expectedVersion = request.get("expectedVersion");

        // 2. Executam check-in-ul.
        reservationService.checkIn(id, expectedVersion);

        // 3. Citim rezervarea actualizata.
        Map<String, Object> response =
                reservationService.getById(id);

        // 4. Returnam rezultatul.
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/check-out")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> checkOut(
            @PathVariable Long id,
            @RequestBody Map<String, Long> request) {

        // 1. Citim versiunea rezervarii.
        Long expectedVersion = request.get("expectedVersion");

        // 2. Executam operatia de check-out.
        reservationService.checkOut(id, expectedVersion);

        // 3. Citim rezervarea actualizata.
        Map<String, Object> response =
                reservationService.getById(id);

        // 4. Returnam rezultatul.
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> update(
            @PathVariable Long id,
            @RequestBody ReservationUpdateRequest request) {

        // 1. Modificam rezervarea.
        reservationService.update(id, request);

        // 2. Citim rezervarea actualizata.
        Map<String, Object> response =
                reservationService.getById(id);

        // 3. Returnam rezultatul.
        return ResponseEntity.ok(response);
    }


}
