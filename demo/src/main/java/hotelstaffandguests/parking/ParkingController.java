package hotelstaffandguests.parking;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest/parking")
@PreAuthorize("hasRole('GUEST')")
public class ParkingController {

    private final ParkingService service;

    public ParkingController(ParkingService service) {
        this.service = service;
    }

    @GetMapping
    public ParkingService.Overview overview(
            @RequestParam(required = false) Long reservationId) {

        return service.overview(reservationId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParkingService.Booking create(
            @RequestBody ParkingService.BookingRequest request) {

        return service.create(request);
    }

    @PostMapping("/{id}/cancel")
    public ParkingService.Booking cancel(
            @PathVariable Long id) {

        return service.cancel(id);
    }
}