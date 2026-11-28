
package hotelstaffandguests.guest;

import hotelstaffandguests.guest.dto.GuestResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PathVariable;
import hotelstaffandguests.guest.dto.GuestRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import hotelstaffandguests.guest.dto.GuestUpdateRequest;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/guests")
public class GuestController {

    private final GuestService guestService;

    public GuestController(GuestService guestService) {
        this.guestService = guestService;
    }

    // GET /api/v1/guests
    // Returneaza lista paginata a oaspetilor.

    // GET /api/v1/guests
    // Lista paginata cu filtre optionale.
    @GetMapping
    public Map<String, Object> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String lastName,
            @RequestParam(required = false) Boolean active
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pagina sau dimensiunea este invalida."
            );
        }

        Page<GuestResponse> result = guestService
                .findFiltered(
                        lastName,
                        active,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by("id")
                        )
                )
                .map(GuestResponse::from);

        return Map.of(
                "items", result.getContent(),
                "page", result.getNumber(),
                "size", result.getSize(),
                "total", result.getTotalElements()
        );
    }


    // GET /api/v1/guests/{id}
    // Returneaza un oaspete dupa ID.
    @GetMapping("/{id}")
    public GuestResponse findById(@PathVariable Long id) {
        return GuestResponse.from(
                guestService.findById(id)
        );
    }

    // POST /api/v1/guests
    // Creeaza un oaspete nou si returneaza 201 Created.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuestResponse create(
            @RequestBody GuestRequest request
    ) {
        return GuestResponse.from(
                guestService.create(request)
        );
    }

    // PUT /api/v1/guests/{id}
    // Actualizeaza un oaspete existent.
    @PutMapping("/{id}")
    public GuestResponse update(
            @PathVariable Long id,
            @RequestBody GuestUpdateRequest request
    ) {
        return GuestResponse.from(
                guestService.update(id, request)
        );
    }

    // DELETE /api/v1/guests/{id}
    // Sterge un oaspete, respectand integritatea datelor.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        guestService.delete(id);
    }

}
