package hotelstaffandguests.ai;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest/concierge")
@PreAuthorize("hasRole('GUEST')")
public class GuestConciergeController {

    private final GuestConciergeService service;

    public GuestConciergeController(
            GuestConciergeService service) {
        this.service = service;
    }

    @PostMapping
    public GuestConciergeService.Answer ask(
            @RequestBody GuestConciergeService.Question request) {

        return service.ask(request);
    }
}