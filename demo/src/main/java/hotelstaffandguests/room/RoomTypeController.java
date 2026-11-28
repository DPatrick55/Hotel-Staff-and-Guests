
package hotelstaffandguests.room;

import hotelstaffandguests.room.dto.RoomTypeResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;

import hotelstaffandguests.room.dto.RoomTypeRequest;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/room-types")
public class RoomTypeController {

    private final RoomTypeService roomTypeService;

    public RoomTypeController(RoomTypeService roomTypeService) {
        this.roomTypeService = roomTypeService;
    }


    // GET /api/v1/room-types
    // Listare paginata cu filtre optionale.
    @GetMapping
    public Map<String, Object> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer capacity
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pagina sau dimensiunea este invalida."
            );
        }

        Page<RoomTypeResponse> result = roomTypeService
                .findFiltered(
                        name,
                        capacity,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by("id")
                        )
                )
                .map(RoomTypeResponse::from);

        return Map.of(
                "items", result.getContent(),
                "page", result.getNumber(),
                "size", result.getSize(),
                "total", result.getTotalElements()
        );
    }


    // GET /api/v1/room-types/{id}
    // Returneaza tipul de camera sau 404 daca nu exista.
    @GetMapping("/{id}")
    public RoomTypeResponse findById(@PathVariable Long id) {
        return RoomTypeResponse.from(
                roomTypeService.findById(id)
        );
    }

    // POST /api/v1/room-types
    // Creeaza un tip de camera. Acces: ADMIN.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomTypeResponse create(
            @RequestBody RoomTypeRequest request
    ) {
        return RoomTypeResponse.from(
                roomTypeService.create(request)
        );
    }

    // PUT /api/v1/room-types/{id}
    // Modifica un tip de camera existent. Acces: ADMIN.
    @PutMapping("/{id}")
    public RoomTypeResponse update(
            @PathVariable Long id,
            @RequestBody RoomTypeRequest request
    ) {
        return RoomTypeResponse.from(
                roomTypeService.update(id, request)
        );
    }
    // DELETE /api/v1/room-types/{id}
    // Sterge un tip de camera. Acces: ADMIN.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {

        roomTypeService.delete(id);

        return ResponseEntity.noContent().build();
    }

}
