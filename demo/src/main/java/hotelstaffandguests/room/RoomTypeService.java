
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;
import hotelstaffandguests.hotel.HotelRepository;
import hotelstaffandguests.room.dto.RoomTypeRequest;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class RoomTypeService {

    private final RoomTypeRepository roomTypeRepository;
    private final HotelRepository hotelRepository;

    public RoomTypeService(
            RoomTypeRepository roomTypeRepository,
            HotelRepository hotelRepository
    ) {
        this.roomTypeRepository = roomTypeRepository;
        this.hotelRepository = hotelRepository;
    }

    // Returneaza lista paginata a tipurilor de camere.
    public Page<RoomType> findAll(Pageable pageable) {
        return roomTypeRepository.findAll(pageable);
    }

    // Returneaza tipurile de camere filtrate si paginate.
    public Page<RoomType> findFiltered(
            String name,
            Integer capacity,
            Pageable pageable
    ) {
        return roomTypeRepository.findFiltered(
                name,
                capacity,
                pageable
        );
    }

    // Returneaza un tip de camera dupa ID.
    public RoomType findById(Long id) {
        return roomTypeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Tipul de camera nu exista."
                ));
    }

    // Creeaza un tip de camera pentru hotelul instalatiei.
    @Transactional
    public RoomType create(RoomTypeRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele sunt obligatorii."
            );
        }

        // Validare nume.
        if (request.name() == null ||
                request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele tipului de camera este obligatoriu."
            );
        }

        String name = request.name().trim();

        if (name.length() > 80) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele nu poate depasi 80 de caractere."
            );
        }

        // Validare capacitate.
        if (request.capacity() == null ||
                request.capacity() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Capacitatea trebuie sa fie mai mare decat zero."
            );
        }

        // Validare tarif.
        BigDecimal baseRate = request.baseRate();

        if (baseRate == null ||
                baseRate.signum() < 0 ||
                baseRate.scale() > 2 ||
                baseRate.compareTo(
                        new BigDecimal("99999999.99")
                ) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tariful trebuie sa fie intre 0 si 99999999.99, " +
                            "cu maximum doua zecimale."
            );
        }

        // Instalatia trebuie sa contina un singur hotel.
        List<Hotel> hotels = hotelRepository.findAll();

        if (hotels.size() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Configuratia trebuie sa contina exact un hotel."
            );
        }

        Hotel hotel = hotels.get(0);

        // Verificam unicitatea numelui in cadrul hotelului.
        if (roomTypeRepository.existsByHotelAndName(hotel, name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exista deja un tip de camera cu acest nume."
            );
        }

        // Construim entitatea.
        RoomType roomType = new RoomType();

        roomType.setHotel(hotel);
        roomType.setName(name);
        roomType.setCapacity(request.capacity());
        roomType.setBaseRate(baseRate);

        // Salvam si verificam constrangerile din MySQL.
        try {
            return roomTypeRepository.saveAndFlush(roomType);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tipul de camera nu poate fi creat " +
                            "din cauza unei constrangeri de integritate.",
                    exception
            );
        }
    }

    // Modifica un tip de camera existent.
    @Transactional
    public RoomType update(Long id, RoomTypeRequest request) {

        RoomType roomType = findById(id);

        if (request == null ||
                request.name() == null ||
                request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele tipului de camera este obligatoriu."
            );
        }

        String name = request.name().trim();

        if (name.length() > 80) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele nu poate depasi 80 de caractere."
            );
        }

        if (request.capacity() == null ||
                request.capacity() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Capacitatea trebuie sa fie mai mare decat zero."
            );
        }

        BigDecimal baseRate = request.baseRate();

        if (baseRate == null ||
                baseRate.signum() < 0 ||
                baseRate.scale() > 2 ||
                baseRate.compareTo(
                        new BigDecimal("99999999.99")
                ) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tariful este invalid."
            );
        }

        // Verificam numele doar daca se schimba.
        if (!roomType.getName().equals(name) &&
                roomTypeRepository.existsByHotelAndName(
                        roomType.getHotel(), name
                )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exista deja un tip de camera cu acest nume."
            );
        }

        roomType.setName(name);
        roomType.setCapacity(request.capacity());
        roomType.setBaseRate(baseRate);

        try {
            return roomTypeRepository.saveAndFlush(roomType);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Modificarea incalca o constrangere de integritate.",
                    exception
            );
        }
    }

    // Sterge un tip de camera daca nu este folosit de camere.
    @Transactional
    public void delete(Long id) {

        // Daca ID-ul nu exista, findById returneaza 404.
        RoomType roomType = findById(id);

        try {
            // Stergerea este executata imediat in baza de date.

            roomTypeRepository.delete(roomType);
            roomTypeRepository.flush();


        } catch (DataIntegrityViolationException exception) {
            // O relatie FK impiedica stergerea.
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tipul de camera nu poate fi sters deoarece " +
                            "este utilizat de alte inregistrari.",
                    exception
            );
        }
    }

}
