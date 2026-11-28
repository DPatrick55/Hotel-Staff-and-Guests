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

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class GuestReservationService {

    private final ReservationRepository reservationRepository;

    private final UserAccountRepository userAccountRepository;

    public GuestReservationService(
            ReservationRepository reservationRepository,
            UserAccountRepository userAccountRepository
    ) {

        this.reservationRepository = reservationRepository;

        this.userAccountRepository = userAccountRepository;
    }

    // ==============================
    // IDENTIFICAREA CLIENTULUI CURENT
    // ==============================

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

                reservation.getCreatedAt()
        );
    }
}