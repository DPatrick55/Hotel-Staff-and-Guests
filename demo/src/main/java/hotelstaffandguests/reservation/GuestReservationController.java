package hotelstaffandguests.reservation;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.net.URI;
import org.springframework.data.web.PagedModel;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/guest/reservations")
@PreAuthorize("hasRole('GUEST')")
public class GuestReservationController {

    private final GuestReservationService guestReservationService;

    public GuestReservationController(
            GuestReservationService guestReservationService
    ) {

        this.guestReservationService =
                guestReservationService;
    }

    // ==============================
    // LISTA REZERVARILOR PERSONALE
    // ==============================


    @PostMapping
    public ResponseEntity<GuestReservationResponse> createBooking(
            @RequestBody GuestReservationService.BookingRequest request) {

        GuestReservationResponse result =
                guestReservationService.createBooking(request);

        return ResponseEntity.created(
                URI.create("/api/v1/guest/reservations/" + result.id())
        ).body(result);
    }

    @GetMapping
    public PagedModel<GuestReservationResponse> getMyReservations(

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        Page<GuestReservationResponse> reservations =
                guestReservationService.getMyReservations(
                        page,
                        size
                );

        return new PagedModel<>(reservations);
    }

    // ==============================
    // DETALII REZERVARE PERSONALA
    // ==============================

    public record CancelRequest(Long expectedVersion) {}

    @PostMapping("/{reservationId}/cancel")
    public GuestReservationResponse cancelBooking(
            @PathVariable Long reservationId,
            @RequestBody CancelRequest request) {

        return guestReservationService.cancelBooking(
                reservationId,
                request == null ? null : request.expectedVersion()
        );
    }

    @GetMapping("/{reservationId}")
    public GuestReservationResponse getMyReservation(

            @PathVariable
            Long reservationId
    ) {

        return guestReservationService.getMyReservation(
                reservationId
        );
    }
}