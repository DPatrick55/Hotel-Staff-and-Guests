package hotelstaffandguests.parking;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;
import hotelstaffandguests.reservation.Reservation;
import hotelstaffandguests.reservation.ReservationRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class ParkingService {

    private final JdbcTemplate db;
    private final UserAccountRepository accounts;
    private final ReservationRepository reservations;
    private final Long hotelId;

    @PersistenceContext
    private EntityManager em;

    public ParkingService(
            JdbcTemplate db,
            UserAccountRepository accounts,
            ReservationRepository reservations,
            @Value("${app.hotel-id:1}") Long hotelId) {

        this.db = db;
        this.accounts = accounts;
        this.reservations = reservations;
        this.hotelId = hotelId;
    }

    public record Stay(
            Long id,
            String roomNumber,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record Space(
            int number,
            BigDecimal nightlyRate,
            boolean available
    ) {}

    public record Booking(
            Long id,
            Long reservationId,
            int spaceNumber,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal nightlyRate,
            BigDecimal totalAmount,
            String status
    ) {}

    public record Overview(
            List<Stay> stays,
            Long selectedId,
            List<Space> spaces,
            List<Booking> bookings
    ) {}

    public record BookingRequest(
            Long reservationId,
            Integer spaceNumber,
            BigDecimal expectedTotal
    ) {}

    private LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Bucharest"));
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException missing() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Resursa nu a fost gasita.");
    }

    private Long currentGuestId() {

        var auth = SecurityContextHolder
                .getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie.");
        }

        UserAccount account = accounts
                .findByUsername(auth.getName())
                .orElseThrow(this::missing);

        if (account.getRole() != UserAccount.Role.GUEST
                || account.getGuest() == null
                || !account.canAuthenticate()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul este invalid sau inactiv.");
        }

        return account.getGuest().getId();
    }

    private Stay stay(Reservation r) {

        LocalDate start = r.getCheckIn().isBefore(today())
                ? today() : r.getCheckIn();

        return new Stay(
                r.getId(),
                r.getRoom().getNumber(),
                start,
                r.getCheckOut()
        );
    }

    private final RowMapper<Booking> bookingMapper = (rs, n) ->
            new Booking(
                    rs.getLong("id"),
                    rs.getLong("reservation_id"),
                    rs.getInt("space_number"),
                    rs.getObject("start_date", LocalDate.class),
                    rs.getObject("end_date", LocalDate.class),
                    rs.getBigDecimal("nightly_rate"),
                    rs.getBigDecimal("total_amount"),
                    rs.getString("status")
            );

    public Overview overview(Long reservationId) {

        Long guestId = currentGuestId();

        List<Stay> stays = em.createQuery(
                "SELECT r FROM Reservation r " +
                "WHERE r.primaryGuest.id = :guestId " +
                "AND r.hotel.id = :hotelId " +
                "AND r.status IN :statuses " +
                "AND r.checkOut > :today " +
                "ORDER BY r.checkIn",
                Reservation.class
        )
        .setParameter("guestId", guestId)
        .setParameter("hotelId", hotelId)
        .setParameter("statuses", List.of(
                Reservation.Status.CONFIRMED,
                Reservation.Status.CHECKED_IN))
        .setParameter("today", today())
        .getResultList()
        .stream().map(this::stay).toList();

        List<Booking> bookings = db.query(
                "SELECT * FROM parking_bookings " +
                "WHERE guest_id=? ORDER BY id DESC LIMIT 50",
                bookingMapper, guestId);

        Stay selected = reservationId == null
                ? (stays.isEmpty() ? null : stays.get(0))
                : stays.stream()
                    .filter(r -> r.id().equals(reservationId))
                    .findFirst().orElseThrow(this::missing);

        if (selected == null) {
            return new Overview(stays, null, List.of(), bookings);
        }

        List<Space> spaces = db.query(
                "SELECT s.number, s.nightly_rate, " +
                "NOT EXISTS (SELECT 1 FROM parking_bookings b " +
                "WHERE b.space_number=s.number " +
                "AND b.status='ACTIVE' " +
                "AND b.start_date < ? AND b.end_date > ?) AS free " +
                "FROM parking_spaces s WHERE s.active=TRUE " +
                "ORDER BY s.number",
                (rs,n) -> new Space(
                        rs.getInt("number"),
                        rs.getBigDecimal("nightly_rate"),
                        rs.getBoolean("free")),
                selected.endDate(), selected.startDate());

        return new Overview(
                stays, selected.id(), spaces, bookings);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking create(BookingRequest request) {

        Long guestId = currentGuestId();

        if (request == null
                || request.reservationId() == null
                || request.reservationId() <= 0
                || request.spaceNumber() == null
                || request.spaceNumber() <= 0
                || request.expectedTotal() == null) {

            throw bad("Datele rezervarii de parcare sunt invalide.");
        }

        Reservation r = reservations
                .findByIdForUpdate(request.reservationId())
                .orElseThrow(this::missing);

        if (!r.getPrimaryGuest().getId().equals(guestId)
                || !r.getHotel().getId().equals(hotelId)) {

            throw missing();
        }

        if (r.getStatus() != Reservation.Status.CONFIRMED
                && r.getStatus() != Reservation.Status.CHECKED_IN) {

            throw conflict("Rezervarea hoteliera nu este eligibila.");
        }

        Stay stay = stay(r);

        long nights = ChronoUnit.DAYS.between(
                stay.startDate(), stay.endDate());

        if (nights <= 0 || nights > 365) {
            throw conflict("Perioada parcarii este invalida.");
        }

        Long existing = db.queryForObject(
                "SELECT COUNT(*) FROM parking_bookings " +
                "WHERE reservation_id=? AND status='ACTIVE'",
                Long.class, r.getId());

        if (existing != null && existing > 0) {
            throw conflict("Ai deja un loc pentru acest sejur.");
        }

        List<BigDecimal> rates = db.query(
                "SELECT nightly_rate FROM parking_spaces " +
                "WHERE number=? AND active=TRUE FOR UPDATE",
                (rs,n) -> rs.getBigDecimal(1),
                request.spaceNumber());

        if (rates.isEmpty()) throw missing();

        BigDecimal rate = rates.get(0);

        Long overlaps = db.queryForObject(
                "SELECT COUNT(*) FROM parking_bookings " +
                "WHERE space_number=? AND status='ACTIVE' " +
                "AND start_date < ? AND end_date > ?",
                Long.class,
                request.spaceNumber(),
                stay.endDate(),
                stay.startDate());

        if (overlaps != null && overlaps > 0) {
            throw conflict("Locul de parcare nu mai este disponibil.");
        }

        BigDecimal total = rate.multiply(
                BigDecimal.valueOf(nights));

        if (total.precision() > 12
                || total.compareTo(request.expectedTotal()) != 0) {

            throw conflict("Tariful s-a modificat. Actualizeaza oferta.");
        }

        db.update(
                "INSERT INTO parking_bookings " +
                "(reservation_id,guest_id,space_number,start_date," +
                "end_date,nightly_rate,total_amount,status) " +
                "VALUES (?,?,?,?,?,?,?,'ACTIVE')",
                r.getId(), guestId, request.spaceNumber(),
                stay.startDate(), stay.endDate(), rate, total);

        return db.queryForObject(
                "SELECT * FROM parking_bookings " +
                "WHERE reservation_id=? AND status='ACTIVE'",
                bookingMapper, r.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking cancel(Long id) {

        Long guestId = currentGuestId();

        if (id == null || id <= 0) throw bad("ID invalid.");

        List<Booking> found = db.query(
                "SELECT * FROM parking_bookings " +
                "WHERE id=? AND guest_id=? FOR UPDATE",
                bookingMapper, id, guestId);

        if (found.isEmpty()) throw missing();

        if ("ACTIVE".equals(found.get(0).status())) {

            db.update(
                    "UPDATE parking_bookings " +
                    "SET status='CANCELLED',closed_at=CURRENT_TIMESTAMP " +
                    "WHERE id=? AND guest_id=? AND status='ACTIVE'",
                    id, guestId);
        }

        return db.queryForObject(
                "SELECT * FROM parking_bookings " +
                "WHERE id=? AND guest_id=?",
                bookingMapper, id, guestId);
    }
}
