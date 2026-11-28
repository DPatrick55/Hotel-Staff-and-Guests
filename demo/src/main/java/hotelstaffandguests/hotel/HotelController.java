
package hotelstaffandguests.hotel;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/hotels")
public class HotelController {

    private final HotelService service;

    public HotelController(HotelService service) {
        this.service = service;
    }

    // 1. Listam toate hotelurile.
    @GetMapping
    public List<Hotel> findAll() {
        return service.findAll();
    }

    // 2. Cautam un hotel dupa ID.
    @GetMapping("/{id}")
    public ResponseEntity<Hotel> findById(@PathVariable Long id) {
        Hotel hotel = service.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Hotelul nu a fost gasit."
                ));

        return ResponseEntity.ok(hotel);
    }

    // 3. Cream un hotel nou.
    @PostMapping
    public ResponseEntity<Hotel> create(@RequestBody Hotel hotel) {
        hotel.setId(null);

        Hotel saved = service.save(hotel);

        return ResponseEntity
                .created(URI.create("/hotels/" + saved.getId()))
                .body(saved);
    }

    // 4. Actualizam toate informatiile hotelului.
    @PutMapping("/{id}")
    public ResponseEntity<Hotel> update(
            @PathVariable Long id,
            @RequestBody Hotel input
    ) {
        Hotel hotel = service.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Hotelul nu a fost gasit."
                ));

        hotel.setName(input.getName());
        hotel.setAddress(input.getAddress());
        hotel.setPhone(input.getPhone());
        hotel.setTimezone(input.getTimezone());

        Hotel updated = service.save(hotel);

        return ResponseEntity.ok(updated);
    }

    // 5. Stergem un hotel existent.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Hotel hotel = service.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Hotelul nu a fost gasit."
                ));

        service.delete(hotel);

        return ResponseEntity.noContent().build();
    }
}
