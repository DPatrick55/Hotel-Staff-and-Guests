package hotelstaffandguests.reservation;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.springframework.http.HttpStatus;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.server.ResponseStatusException;

import java.time.temporal.ChronoUnit;
import java.time.LocalDate;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import hotelstaffandguests.guest.Guest;
import hotelstaffandguests.guest.GuestRepository;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.reservation.dto.ReservationCreateRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Isolation;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class GuestReservationService {

    private final ReservationRepository reservationRepository;

    private final UserAccountRepository userAccountRepository;
    private final ReservationService reservationService;
    private final GuestRepository guestRepository;
    private final RoomRepository roomRepository;
    private final Long hotelId;

    public GuestReservationService(
            ReservationRepository reservationRepository,
            UserAccountRepository userAccountRepository,
            ReservationService reservationService,
            GuestRepository guestRepository,
            RoomRepository roomRepository,
            @Value("${app.hotel-id:1}") Long hotelId
    ) {

        this.reservationRepository = reservationRepository;

        this.userAccountRepository = userAccountRepository;
        this.reservationService = reservationService;
        this.guestRepository = guestRepository;
        this.roomRepository = roomRepository;
        this.hotelId = hotelId;
    }

    // ==============================
    // IDENTIFICAREA CLIENTULUI CURENT
    // ==============================

    public void validateBookingAccess() {
        getCurrentGuestId();
    }

    private Long getCurrentGuestId() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        if (
                authentication == null ||
                        !authentication.isAuthenticated()
        ) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        String username = authentication.getName();

        UserAccount account = userAccountRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Contul nu mai este disponibil."
                        )
                );

        // Verificam rolul actual din baza de date.
        if (account.getRole() != UserAccount.Role.GUEST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Accesul este permis doar clientilor."
            );
        }

        // Verificam daca exista un profil valid.
        if (
                account.getGuest() == null ||
                        account.getEmployee() != null
        ) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Profilul clientului este invalid."
            );
        }

        // Verificam daca profilul si contul sunt active.
        if (!account.canAuthenticate()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul sau profilul clientului este inactiv."
            );
        }

        return account.getGuest().getId();
    }

    // ==============================
    // LISTAREA REZERVARILOR PERSONALE
    // ==============================

    public Page<GuestReservationResponse> getMyReservations(
            int page,
            int size
    ) {

        Long guestId = getCurrentGuestId();

        // Validam parametrii de paginare.
        if (page < 0 || size < 1 || size > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametrii de paginare sunt invalizi."
            );
        }

        PageRequest pageable = PageRequest.of(
                page,
                size
        );

        return reservationRepository
                .findGuestReservations(
                        guestId,
                        pageable
                )
                .map(this::toResponse);
    }

    // ==============================
    // DETALII REZERVARE PERSONALA
    // ==============================

    public GuestReservationResponse getMyReservation(
            Long reservationId
    ) {

        Long guestId = getCurrentGuestId();

        if (
                reservationId == null ||
                        reservationId <= 0
        ) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identificatorul rezervarii este invalid."
            );
        }

        Reservation reservation = reservationRepository
                .findGuestReservationById(
                        reservationId,
                        guestId
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Rezervarea nu a fost gasita."
                        )
                );

        return toResponse(reservation);
    }

    // ==============================
    // CONVERSIE ENTITATE - DTO
    // ==============================

    public record BookingParticipant(
            String firstName,
            String lastName,
            String type,
            Integer age
    ) {}

    public record BookingRequest(
            Long roomId,
            LocalDate checkIn,
            LocalDate checkOut,
            Integer adultCount,
            List<Integer> childAges,
            List<BookingParticipant> participants,
            BigDecimal expectedTotal
    ) {}

    private String bookingName(String value) {

        if (value == null || value.isBlank()
                || value.strip().length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele participantilor sunt obligatorii."
            );
        }

        return value.strip();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GuestReservationResponse createBooking(
            BookingRequest request) {

        Long primaryId = getCurrentGuestId();

        if (request == null
                || request.roomId() == null
                || request.roomId() <= 0
                || request.checkIn() == null
                || request.checkOut() == null
                || request.adultCount() == null
                || request.adultCount() < 1
                || request.adultCount() > 10
                || request.childAges() == null
                || request.childAges().size() > 9
                || request.participants() == null
                || request.participants().size() > 9
                || request.expectedTotal() == null
                || request.expectedTotal().signum() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele rezervarii sunt invalide."
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        long nights = ChronoUnit.DAYS.between(
                request.checkIn(), request.checkOut()
        );

        if (request.checkIn().isBefore(today)
                || nights < 1 || nights > 365) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Perioada rezervarii este invalida."
            );
        }

        int total = request.adultCount()
                + request.childAges().size();

        if (total > 10
                || request.participants().size() != total - 1) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul participantilor este invalid."
            );
        }

        int adults = 1;
        List<Integer> ages = new ArrayList<>();

        for (BookingParticipant p : request.participants()) {

            if (p == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Participant invalid."
                );
            }

            bookingName(p.firstName());
            bookingName(p.lastName());

            if ("ADULT".equals(p.type()) && p.age() == null) {

                adults++;

            } else if ("CHILD".equals(p.type())
                    && p.age() != null
                    && p.age() >= 0
                    && p.age() <= 17) {

                ages.add(p.age());

            } else {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Clasificarea participantului este invalida."
                );
            }
        }

        if (adults != request.adultCount()
                || !ages.equals(request.childAges())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Participantii nu corespund configuratiei sejurului."
            );
        }

        Room room = roomRepository
                .findByIdForUpdate(request.roomId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Camera nu exista."
                ));

        if (!hotelId.equals(room.getHotel().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista in hotelul curent."
            );
        }

        Guest primary = guestRepository.findById(primaryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Profilul clientului nu este disponibil."
                ));

        if (!primary.isActive()
                || primary.getPhone() == null
                || primary.getPhone().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Profilul titularului este incomplet."
            );
        }

        List<Long> guestIds = new ArrayList<>();
        Map<Long, Integer> childGuestAges = new LinkedHashMap<>();

        guestIds.add(primaryId);

        for (BookingParticipant p : request.participants()) {

            Guest guest = new Guest();

            guest.setFirstName(bookingName(p.firstName()));
            guest.setLastName(bookingName(p.lastName()));
            guest.setPhone(primary.getPhone());
            guest.setEmail(null);
            guest.setActive(true);

            Guest saved = guestRepository.saveAndFlush(guest);

            guestIds.add(saved.getId());

            if ("CHILD".equals(p.type())) {
                childGuestAges.put(saved.getId(), p.age());
            }
        }

        ReservationCreateRequest data =
                new ReservationCreateRequest();

        data.setRoomId(room.getId());
        data.setPrimaryGuestId(primaryId);
        data.setGuestIds(guestIds);
        data.setCheckIn(request.checkIn());
        data.setCheckOut(request.checkOut());
        data.setAdultCount(adults);
        data.setChildAges(ages);
        data.setChildGuestAges(childGuestAges);

        Reservation saved = reservationService.create(data);

        if (saved.getTotalAmount()
                .compareTo(request.expectedTotal()) != 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tariful s-a modificat. Verificati din nou disponibilitatea."
            );
        }

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GuestReservationResponse cancelBooking(
            Long id, Long expectedVersion) {

        Long guestId = getCurrentGuestId();

        if (id == null || id <= 0
                || expectedVersion == null
                || expectedVersion < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele anularii sunt invalide."
            );
        }

        Reservation reservation = reservationRepository
                .findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rezervarea nu a fost gasita."
                ));

        if (!reservation.getPrimaryGuest().getId().equals(guestId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu a fost gasita."
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        if (reservation.getStatus() != Reservation.Status.CANCELLED
                && reservation.getCheckIn().isBefore(today)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Data sosirii a trecut."
            );
        }

        return toResponse(
                reservationService.cancel(id, expectedVersion)
        );
    }

    private GuestReservationResponse toResponse(
            Reservation reservation
    ) {

        long nights = ChronoUnit.DAYS.between(
                reservation.getCheckIn(),
                reservation.getCheckOut()
        );

        return new GuestReservationResponse(

                reservation.getId(),

                reservation.getHotel().getName(),

                reservation.getRoom().getNumber(),

                reservation.getRoom()
                        .getRoomType()
                        .getName(),

                reservation.getCheckIn(),

                reservation.getCheckOut(),

                reservation.getGuestCount(),

                nights,

                reservation.getNightlyRate(),

                reservation.getTotalAmount(),

                reservation.getStatus(),

                reservation.getCheckedInAt(),

                reservation.getCheckedOutAt(),

                reservation.getCreatedAt(),

                reservation.getVersion()
        );
    }
}