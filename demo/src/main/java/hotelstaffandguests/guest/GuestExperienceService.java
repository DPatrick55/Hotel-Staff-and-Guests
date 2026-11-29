package hotelstaffandguests.guest;

import hotelstaffandguests.account.*;
import hotelstaffandguests.reservation.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class GuestExperienceService {

    private final JdbcTemplate db;
    private final UserAccountRepository accounts;
    private final ReservationRepository reservations;
    private final Long hotelId;

    public GuestExperienceService(
            JdbcTemplate db,
            UserAccountRepository accounts,
            ReservationRepository reservations,
            @Value("${app.hotel-id:1}") Long hotelId) {

        this.db = db;
        this.accounts = accounts;
        this.reservations = reservations;
        this.hotelId = hotelId;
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
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Contul nu exista."));

        if (account.getRole() != UserAccount.Role.GUEST
                || account.getGuest() == null
                || account.getEmployee() != null
                || !account.canAuthenticate()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul clientului este invalid.");
        }

        return account.getGuest().getId();
    }

    public Map<String,Object> hotelInfo() {

        currentGuestId();

        var hotels = db.queryForList(
                "SELECT id,name,address,phone FROM hotels WHERE id=?",
                hotelId);

        if (hotels.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Hotelul nu exista.");
        }

        var roomTypes = db.queryForList(
                "SELECT id,name,capacity,base_rate AS baseRate " +
                "FROM room_types WHERE hotel_id=? ORDER BY name",
                hotelId);

        return Map.of(
                "hotel", hotels.get(0),
                "roomTypes", roomTypes);
    }

    public record ReviewRequest(
            Long reservationId,
            Integer rating,
            String body) {}

    public Map<String,Object> reviews() {

        Long guestId = currentGuestId();

        var eligible = db.queryForList(
                "SELECT r.id,r.check_in AS checkIn," +
                "r.check_out AS checkOut,rm.number AS roomNumber " +
                "FROM reservations r JOIN rooms rm ON rm.id=r.room_id " +
                "WHERE r.primary_guest_id=? AND r.hotel_id=? " +
                "AND r.status='CHECKED_OUT' " +
                "AND NOT EXISTS (SELECT 1 FROM hotel_reviews v " +
                "WHERE v.reservation_id=r.id) " +
                "ORDER BY r.id DESC LIMIT 100",
                guestId,hotelId);

        var reviews = db.queryForList(
                "SELECT v.id,v.rating,v.body,v.created_at AS createdAt " +
                "FROM hotel_reviews v " +
                "JOIN reservations r ON r.id=v.reservation_id " +
                "WHERE r.hotel_id=? ORDER BY v.id DESC LIMIT 50",
                hotelId);

        var summary = db.queryForMap(
                "SELECT COUNT(*) AS totalReviews, " +
                "COALESCE(AVG(v.rating),0) AS averageRating " +
                "FROM hotel_reviews v " +
                "JOIN reservations r ON r.id=v.reservation_id " +
                "WHERE r.hotel_id=?",
                hotelId);

        return Map.of(
                "eligible",eligible,
                "reviews",reviews,
                "summary",summary);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String,Object> createReview(
            ReviewRequest request) {

        Long guestId = currentGuestId();

        if (request == null
                || request.reservationId() == null
                || request.reservationId() <= 0
                || request.rating() == null
                || request.rating() < 1
                || request.rating() > 5
                || request.body() == null
                || request.body().isBlank()
                || request.body().strip().length() > 1500) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele recenziei sunt invalide.");
        }

        Reservation r = reservations
                .findByIdForUpdate(request.reservationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rezervarea nu exista."));

        if (!r.getPrimaryGuest().getId().equals(guestId)
                || !r.getHotel().getId().equals(hotelId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista.");
        }

        if (r.getStatus() != Reservation.Status.CHECKED_OUT) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Recenziile sunt permise dupa check-out.");
        }

        Long count = db.queryForObject(
                "SELECT COUNT(*) FROM hotel_reviews " +
                "WHERE reservation_id=?",
                Long.class,r.getId());

        if (count != null && count > 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ai publicat deja o recenzie pentru acest sejur.");
        }

        db.update(
                "INSERT INTO hotel_reviews " +
                "(reservation_id,rating,body) VALUES (?,?,?)",
                r.getId(),
                request.rating(),
                request.body().strip());

        return db.queryForMap(
                "SELECT id,rating,body,created_at AS createdAt " +
                "FROM hotel_reviews WHERE reservation_id=?",
                r.getId());
    }
}