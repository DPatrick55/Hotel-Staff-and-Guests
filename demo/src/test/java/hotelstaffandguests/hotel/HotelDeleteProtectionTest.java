
package hotelstaffandguests.hotel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import jakarta.persistence.EntityManager;

@Transactional
@SpringBootTest(properties = "bootstrap.enabled=false")
class HotelDeleteProtectionTest {
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private HotelService hotelService;

    @Test
    void cannotDeleteHotelWithDependencies() {

        Hotel hotel = hotelService.findById(1L)
                .orElseThrow();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.delete(hotel)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertTrue(hotelService.findById(1L).isPresent());
    }

    @Test
    void rejectsHotelWithEmptyName() {

        Hotel hotel = new Hotel();
        hotel.setName("   ");
        hotel.setAddress("Strada Test 1");
        hotel.setPhone("0700000000");
        hotel.setTimezone("Europe/Bucharest");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void rejectsInvalidTimezone() {

        Hotel hotel = new Hotel();
        hotel.setName("Hotel Test");
        hotel.setAddress("Strada Test 1");
        hotel.setPhone("0700000000");
        hotel.setTimezone("FusOrar/Inexistent");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void updatesAllHotelFields() {

        Hotel hotel = hotelService.findById(1L)
                .orElseThrow();

        hotel.setName("Hotel Actualizat Test");
        hotel.setAddress("Strada Test 100");
        hotel.setPhone("0712345678");
        hotel.setTimezone("Europe/Paris");

        hotelService.save(hotel);

        // Verificam modificarile in baza de date.
        entityManager.flush();
        entityManager.clear();

        Hotel updated = hotelService.findById(1L)
                .orElseThrow();

        assertEquals("Hotel Actualizat Test", updated.getName());
        assertEquals("Strada Test 100", updated.getAddress());
        assertEquals("0712345678", updated.getPhone());
        assertEquals("Europe/Paris", updated.getTimezone());
    }

    @Test
    void rejectsHotelWithEmptyAddress() {

        Hotel hotel = new Hotel();
        hotel.setName("Hotel Test");
        hotel.setAddress("   ");
        hotel.setPhone("0700000000");
        hotel.setTimezone("Europe/Bucharest");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void rejectsHotelWithEmptyPhone() {

        Hotel hotel = new Hotel();
        hotel.setName("Hotel Test");
        hotel.setAddress("Strada Test 1");
        hotel.setPhone("   ");
        hotel.setTimezone("Europe/Bucharest");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void rejectsPhoneLongerThan30Characters() {

        Hotel hotel = new Hotel();
        hotel.setName("Hotel Test");
        hotel.setAddress("Strada Test 1");
        hotel.setPhone("0".repeat(31));
        hotel.setTimezone("Europe/Bucharest");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void rejectsHotelNameLongerThan150Characters() {

        Hotel hotel = new Hotel();
        hotel.setName("A".repeat(151));
        hotel.setAddress("Strada Test 1");
        hotel.setPhone("0700000000");
        hotel.setTimezone("Europe/Bucharest");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> hotelService.save(hotel)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void usesDefaultTimezoneWhenMissing() {

        Hotel hotel = hotelService.findById(1L)
                .orElseThrow();

        // Simulam lipsa fusului orar.
        hotel.setTimezone(null);

        // Serviciul trebuie sa aplice valoarea implicita.
        Hotel saved = hotelService.save(hotel);

        assertEquals(
                "Europe/Bucharest",
                saved.getTimezone()
        );
    }

}
