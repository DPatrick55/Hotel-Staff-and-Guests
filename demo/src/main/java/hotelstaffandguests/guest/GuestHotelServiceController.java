package hotelstaffandguests.guest;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest/services")
@PreAuthorize("hasRole('GUEST')")
public class GuestHotelServiceController {

    private final GuestHotelService service;

    public GuestHotelServiceController(
            GuestHotelService service) {
        this.service = service;
    }

    @GetMapping
    public GuestHotelService.Overview overview() {
        return service.overview();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuestHotelService.RequestView create(
            @RequestBody GuestHotelService.ServiceRequest request) {

        return service.create(request);
    }
}
