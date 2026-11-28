
package hotelstaffandguests.room;

import hotelstaffandguests.hotel.Hotel;
import hotelstaffandguests.hotel.HotelRepository;
import hotelstaffandguests.room.dto.RoomRequest;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import hotelstaffandguests.room.dto.RoomUpdateRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RoomService {

    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final HotelRepository hotelRepository;
    private final JdbcTemplate jdbcTemplate;

    public RoomService(
            RoomRepository roomRepository,
            RoomTypeRepository roomTypeRepository,
            HotelRepository hotelRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.roomRepository = roomRepository;
        this.roomTypeRepository = roomTypeRepository;
        this.hotelRepository = hotelRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // GET /api/v1/rooms
    public Page<Room> findAll(Pageable pageable) {
        return roomRepository.findAll(pageable);
    }

    // Returneaza camerele filtrate si paginate.
    public Page<Room> findFiltered(
            String number,
            Long roomTypeId,
            Room.OperationalStatus operationalStatus,
            Pageable pageable
    ) {
        return roomRepository.findFiltered(
                number,
                roomTypeId,
                operationalStatus,
                pageable
        );
    }

    // GET /api/v1/rooms/{id}
    public Room findById(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Camera nu exista."
                ));
    }

    // POST /api/v1/rooms
    @Transactional
    public Room create(RoomRequest request) {

        // Verificam datele primite.
        if (request.roomTypeId() == null
                || request.roomTypeId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipul camerei este obligatoriu."
            );
        }

        if (request.number() == null
                || request.number().isBlank()
                || request.number().trim().length() > 15) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul camerei este invalid."
            );
        }

        if (request.floor() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Etajul este obligatoriu."
            );
        }

        if (request.operationalStatus() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Starea operationala este obligatorie."
            );
        }

        // Instalarea are un singur hotel activ.
        List<Hotel> hotels = hotelRepository.findAll();

        if (hotels.size() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Configuratia hotelului este invalida."
            );
        }

        Hotel hotel = hotels.get(0);

        // Tipul camerei trebuie sa existe.
        RoomType roomType = roomTypeRepository
                .findById(request.roomTypeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Tipul camerei nu exista."
                ));

        // Tipul trebuie sa apartina aceluiasi hotel.
        if (!roomType.getHotel().getId()
                .equals(hotel.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipul camerei apartine altui hotel."
            );
        }

        String number = request.number().trim();

        // Doua camere nu pot avea acelasi numar
        // in cadrul aceluiasi hotel.
        if (roomRepository.existsByHotelAndNumber(
                hotel, number)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Numarul camerei exista deja."
            );
        }

        Room room = new Room();
        room.setHotel(hotel);
        room.setRoomType(roomType);
        room.setNumber(number);
        room.setFloor(request.floor());
        room.setOperationalStatus(
                request.operationalStatus()
        );

        // Regula din documentatie:
        // la creare, camera este CLEAN.
        room.setCleaningStatus(
                Room.CleaningStatus.CLEAN
        );

        try {
            return roomRepository.saveAndFlush(room);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu poate fi creata.",
                    ex
            );
        }
    }

    // PUT /api/v1/rooms/{id}
    @Transactional
    public Room update(Long id, RoomUpdateRequest request) {

        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Camera nu exista."
                ));

        // Verificam versiunea pentru control optimist.
        if (request.version() == null
                || request.version() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Versiunea este obligatorie."
            );
        }

        if (!room.getVersion().equals(request.version())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera a fost modificata intre timp."
            );
        }

        // Validam campurile editabile.
        if (request.roomTypeId() == null
                || request.roomTypeId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipul camerei este invalid."
            );
        }

        if (request.number() == null
                || request.number().isBlank()
                || request.number().trim().length() > 15) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul camerei este invalid."
            );
        }

        if (request.floor() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Etajul este obligatoriu."
            );
        }

        if (request.operationalStatus() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Starea operationala este obligatorie."
            );
        }

        RoomType roomType = roomTypeRepository
                .findById(request.roomTypeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Tipul camerei nu exista."
                ));

        // Tipul camerei trebuie sa apartina aceluiasi hotel.
        if (!roomType.getHotel().getId()
                .equals(room.getHotel().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipul camerei apartine altui hotel."
            );
        }

        String number = request.number().trim();

        // Verificam unicitatea numai daca numarul se schimba.
        if (!room.getNumber().equals(number)
                && roomRepository.existsByHotelAndNumber(
                room.getHotel(), number)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Numarul camerei exista deja."
            );
        }

        // Nu schimbam tipul unei camere cu rezervari active.
        boolean typeChanged = !room.getRoomType().getId()
                .equals(roomType.getId());

        if (typeChanged) {
            Long activeReservations = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM reservations
                    WHERE room_id = ?
                      AND status IN ('CONFIRMED', 'CHECKED_IN')
                    """,
                    Long.class,
                    id
            );

            if (activeReservations != null
                    && activeReservations > 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Tipul camerei nu poate fi schimbat " +
                                "cat timp exista rezervari active."
                );
            }
        }

        // Modificam doar campurile permise.
        room.setRoomType(roomType);
        room.setNumber(number);
        room.setFloor(request.floor());
        room.setOperationalStatus(
                request.operationalStatus()
        );

        // cleaningStatus ramane nemodificat.
        // Hibernate actualizeaza automat version prin @Version.

        try {
            return roomRepository.saveAndFlush(room);
        } catch (DataIntegrityViolationException
                 | OptimisticLockingFailureException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu poate fi modificata.",
                    ex
            );
        }
    }

    // DELETE /api/v1/rooms/{id}
    @Transactional
    public void delete(Long id) {

        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Camera nu exista."
                ));

        try {
            roomRepository.delete(room);
            roomRepository.flush();

        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu poate fi stearsa deoarece " +
                            "este referita de alte inregistrari.",
                    ex
            );
        }
    }

}
