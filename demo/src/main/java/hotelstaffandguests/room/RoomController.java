
package hotelstaffandguests.room;

import hotelstaffandguests.room.dto.RoomResponse;
import org.springframework.web.bind.annotation.PathVariable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import hotelstaffandguests.room.dto.RoomUpdateRequest;
import org.springframework.web.bind.annotation.PutMapping;

import hotelstaffandguests.room.dto.RoomRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    // GET /api/v1/rooms
    // Listare paginata cu filtre optionale.
    @GetMapping
    public Map<String, Object> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String number,
            @RequestParam(required = false) Long roomTypeId,
            @RequestParam(required = false)
            Room.OperationalStatus operationalStatus
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pagina sau dimensiunea este invalida."
            );
        }

        Page<RoomResponse> result = roomService
                .findFiltered(
                        number,
                        roomTypeId,
                        operationalStatus,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by("id")
                        )
                )
                .map(RoomResponse::from);

        return Map.of(
                "items", result.getContent(),
                "page", result.getNumber(),
                "size", result.getSize(),
                "total", result.getTotalElements()
        );
    }


    // GET /api/v1/rooms/{id}
    // Returneaza o camera dupa ID sau 404 daca nu exista.
    @GetMapping("/{id}")
    public RoomResponse findById(@PathVariable Long id) {
        return RoomResponse.from(roomService.findById(id));
    }


    // POST /api/v1/rooms
    // Creeaza o camera si returneaza 201 Created.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse create(@RequestBody RoomRequest request) {
        return RoomResponse.from(roomService.create(request));
    }

    // PUT /api/v1/rooms/{id}
    // Modifica o camera si returneaza 200 OK.
    @PutMapping("/{id}")
    public RoomResponse update(
            @PathVariable Long id,
            @RequestBody RoomUpdateRequest request
    ) {
        return RoomResponse.from(
                roomService.update(id, request)
        );
    }

    // DELETE /api/v1/rooms/{id}
    // Sterge o camera si returneaza 204 No Content.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        roomService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
