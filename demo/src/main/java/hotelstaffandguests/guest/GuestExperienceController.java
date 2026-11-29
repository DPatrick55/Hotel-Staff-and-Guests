package hotelstaffandguests.guest;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest")
@PreAuthorize("hasRole('GUEST')")
public class GuestExperienceController {

    private final GuestExperienceService service;

    public GuestExperienceController(
            GuestExperienceService service) {
        this.service = service;
    }

    @GetMapping("/hotel")
    public Map<String,Object> hotel() {
        return service.hotelInfo();
    }

    @GetMapping("/reviews")
    public Map<String,Object> reviews() {
        return service.reviews();
    }

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> create(
            @RequestBody
            GuestExperienceService.ReviewRequest request) {

        return service.createReview(request);
    }
}