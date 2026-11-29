package hotelstaffandguests.restaurant;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest/restaurant")
@PreAuthorize("hasRole('GUEST')")
public class RestaurantController {

    private final RestaurantService service;

    public RestaurantController(RestaurantService service) {
        this.service = service;
    }

    @GetMapping
    public RestaurantService.Overview overview() {
        return service.overview();
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public RestaurantService.OrderView create(
            @RequestBody RestaurantService.OrderRequest request) {

        return service.create(request);
    }
}