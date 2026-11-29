package hotelstaffandguests.guest;

import java.util.Map;
import java.security.Principal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/guest-activity")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
public class GuestActivityController {

    private final JdbcTemplate db;
    private final Long hotelId;

    public GuestActivityController(
            JdbcTemplate db,
            @Value("${app.hotel-id:1}") Long hotelId) {

        this.db = db;
        this.hotelId = hotelId;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Map<String,Object> overview(Principal principal) {

        Long allowed = db.queryForObject(
                "SELECT COUNT(*) FROM user_accounts a " +
                "JOIN employees e ON e.id=a.employee_id " +
                "WHERE a.username=? AND a.active=TRUE " +
                "AND e.active=TRUE AND e.hotel_id=? " +
                "AND a.role IN ('ADMIN','RECEPTIONIST')",
                Long.class, principal.getName(),hotelId);

        if (allowed == null || allowed == 0) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interzis.");
        }

        var parking = db.queryForList(
                "SELECT b.id,b.reservation_id AS reservationId," +
                "b.space_number AS spaceNumber," +
                "b.start_date AS startDate,b.end_date AS endDate," +
                "b.total_amount AS totalAmount,b.status," +
                "rm.number AS roomNumber " +
                "FROM parking_bookings b " +
                "JOIN reservations r ON r.id=b.reservation_id " +
                "JOIN rooms rm ON rm.id=r.room_id " +
                "WHERE r.hotel_id=? " +
                "ORDER BY b.id DESC LIMIT 100",
                hotelId);

        var orders = db.queryForList(
                "SELECT o.id,o.reservation_id AS reservationId," +
                "o.task_id AS taskId,o.delivery_mode AS deliveryMode," +
                "o.total_amount AS totalAmount,t.status," +
                "t.description,rm.number AS roomNumber " +
                "FROM restaurant_orders o " +
                "JOIN reservations r ON r.id=o.reservation_id " +
                "JOIN tasks t ON t.id=o.task_id " +
                "JOIN rooms rm ON rm.id=r.room_id " +
                "WHERE r.hotel_id=? " +
                "ORDER BY o.id DESC LIMIT 100",
                hotelId);

        var requests = db.queryForList(
                "SELECT t.id,t.title,t.description,t.status," +
                "rm.number AS roomNumber " +
                "FROM tasks t " +
                "JOIN rooms rm ON rm.id=t.room_id " +
                "JOIN user_accounts a ON a.id=t.created_by " +
                "WHERE rm.hotel_id=? AND a.guest_id IS NOT NULL " +
                "AND NOT EXISTS (SELECT 1 FROM restaurant_orders o " +
                "WHERE o.task_id=t.id) " +
                "ORDER BY t.id DESC LIMIT 100",
                hotelId);

        var reviews = db.queryForList(
                "SELECT v.id,v.rating,v.body " +
                "FROM hotel_reviews v " +
                "JOIN reservations r ON r.id=v.reservation_id " +
                "WHERE r.hotel_id=? " +
                "ORDER BY v.id DESC LIMIT 50",
                hotelId);

        var reviewSummary = db.queryForMap(
                "SELECT COUNT(*) AS totalReviews, " +
                "COALESCE(AVG(v.rating),0) AS averageRating " +
                "FROM hotel_reviews v " +
                "JOIN reservations r ON r.id=v.reservation_id " +
                "WHERE r.hotel_id=?",
                hotelId);

        return Map.of(
                "parking",parking,
                "orders",orders,
                "requests",requests,
                "reviews",reviews,
                "reviewSummary",reviewSummary);
    }
}