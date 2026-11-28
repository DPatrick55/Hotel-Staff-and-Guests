
package hotelstaffandguests.hotel;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.EmptyResultDataAccessException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class HotelService {

    private final HotelRepository repository;
    private final JdbcTemplate jdbcTemplate;

    public HotelService(
            HotelRepository repository,
            JdbcTemplate jdbcTemplate
    ) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // 1. Returnam toate hotelurile.
    public List<Hotel> findAll() {
        return repository.findAll();
    }

    // 2. Cautam un hotel dupa ID.
    public Optional<Hotel> findById(Long id) {
        return repository.findById(id);
    }

    // 3. Validam informatiile hotelului.
    private void validateHotel(Hotel hotel) {

        if (hotel == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele hotelului sunt obligatorii."
            );
        }

        // Verificam numele.
        if (hotel.getName() == null
                || hotel.getName().isBlank()
                || hotel.getName().length() > 150) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele hotelului este invalid."
            );
        }

        // Verificam adresa.
        if (hotel.getAddress() == null
                || hotel.getAddress().isBlank()
                || hotel.getAddress().length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adresa hotelului este invalida."
            );
        }

        // Verificam telefonul.
        if (hotel.getPhone() == null
                || hotel.getPhone().isBlank()
                || hotel.getPhone().length() > 30) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefonul hotelului este invalid."
            );
        }

        // Aplicam fusul orar implicit.
        if (hotel.getTimezone() == null
                || hotel.getTimezone().isBlank()) {

            hotel.setTimezone("Europe/Bucharest");
        }

        // Verificam lungimea fusului orar.
        if (hotel.getTimezone().length() > 64) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Fusul orar este invalid."
            );
        }

        // Verificam daca fusul orar exista.
        try {
            ZoneId.of(hotel.getTimezone());
        } catch (DateTimeException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Fusul orar nu este recunoscut."
            );
        }
    }

    // 4. Salvam hotelul intr-o tranzactie.
    @Transactional
    public Hotel save(Hotel hotel) {

        validateHotel(hotel);

        hotel.setName(hotel.getName().trim());
        hotel.setAddress(hotel.getAddress().trim());
        hotel.setPhone(hotel.getPhone().trim());
        hotel.setTimezone(hotel.getTimezone().trim());

        return repository.save(hotel);
    }

    // 5. Stergerea este tranzactionala.
    // Verificarea dependentelor va fi adaugata
    // dupa analiza relatiilor dintre entitati.

    @Transactional
    public void delete(Hotel hotel) {

        if (hotel == null || hotel.getId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Hotelul este invalid."
            );
        }

        Long hotelId = hotel.getId();

        // Blocam randul hotelului pe durata tranzactiei.
        // Astfel evitam inserarea concurenta de dependente
        // intre verificare si stergere.
        try {
            jdbcTemplate.queryForObject(
                    "SELECT id FROM hotels WHERE id = ? FOR UPDATE",
                    Long.class,
                    hotelId
            );
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Hotelul nu a fost gasit."
            );
        }

        Integer hasDependencies = jdbcTemplate.queryForObject(
                """
                SELECT (
                    EXISTS(SELECT 1 FROM room_types WHERE hotel_id = ?)
                    OR EXISTS(SELECT 1 FROM rooms WHERE hotel_id = ?)
                    OR EXISTS(SELECT 1 FROM employees WHERE hotel_id = ?)
                    OR EXISTS(SELECT 1 FROM reservations WHERE hotel_id = ?)
                )
                """,
                Integer.class,
                hotelId, hotelId, hotelId, hotelId
        );

        if (hasDependencies != null && hasDependencies == 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Hotelul nu poate fi sters deoarece are date asociate."
            );
        }

        repository.delete(hotel);
    }

}
