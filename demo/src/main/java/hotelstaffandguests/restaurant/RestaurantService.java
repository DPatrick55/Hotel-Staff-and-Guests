package hotelstaffandguests.restaurant;

import hotelstaffandguests.account.*;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.reservation.*;
import hotelstaffandguests.task.*;
import hotelstaffandguests.notification.NotificationService;
import hotelstaffandguests.room.Room;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.*;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class RestaurantService {

    private final JdbcTemplate db;
    private final UserAccountRepository accounts;
    private final ReservationRepository reservations;
    private final TaskRepository tasks;
    private final NotificationService notifications;
    private final Long hotelId;

    @PersistenceContext
    private EntityManager em;

    public RestaurantService(
            JdbcTemplate db,
            UserAccountRepository accounts,
            ReservationRepository reservations,
            TaskRepository tasks,
            NotificationService notifications,
            @Value("${app.hotel-id:1}") Long hotelId) {

        this.db = db;
        this.accounts = accounts;
        this.reservations = reservations;
        this.tasks = tasks;
        this.notifications = notifications;
        this.hotelId = hotelId;
    }

    public record Product(
            Long id, String name,
            String category, BigDecimal price) {}

    public record Stay(
            Long id, String roomNumber) {}

    public record ItemRequest(
            Long productId, Integer quantity) {}

    public record OrderRequest(
            Long reservationId,
            String deliveryMode,
            List<ItemRequest> items,
            BigDecimal expectedTotal) {}

    public record Line(
            Long productId, String name,
            int quantity, BigDecimal unitPrice) {}

    public record OrderView(
            Long id,
            Long reservationId,
            String deliveryMode,
            BigDecimal totalAmount,
            String status,
            List<Line> items) {}

    public record Overview(
            List<Product> products,
            List<Stay> stays,
            List<OrderView> orders) {}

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

    private UserAccount currentAccount() {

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
                || account.getEmployee() != null
                || !account.canAuthenticate()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul este invalid sau inactiv.");
        }

        return account;
    }

    private List<Line> orderLines(Long orderId) {

        return db.query(
                "SELECT * FROM restaurant_order_items " +
                "WHERE order_id=? ORDER BY product_id",
                (rs,n) -> new Line(
                        rs.getLong("product_id"),
                        rs.getString("product_name"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("unit_price")),
                orderId);
    }

    private List<OrderView> orders(Long guestId) {

        return db.query(
                "SELECT o.*,t.status FROM restaurant_orders o " +
                "JOIN tasks t ON t.id=o.task_id " +
                "WHERE o.guest_id=? ORDER BY o.id DESC LIMIT 50",
                (rs,n) -> new OrderView(
                        rs.getLong("id"),
                        rs.getLong("reservation_id"),
                        rs.getString("delivery_mode"),
                        rs.getBigDecimal("total_amount"),
                        rs.getString("status"),
                        List.of()),
                guestId)
                .stream()
                .map(o -> new OrderView(
                        o.id(), o.reservationId(),
                        o.deliveryMode(), o.totalAmount(),
                        o.status(), orderLines(o.id())))
                .toList();
    }

    public Overview overview() {

        UserAccount account = currentAccount();
        Long guestId = account.getGuest().getId();

        List<Product> products = db.query(
                "SELECT * FROM restaurant_products " +
                "WHERE active=TRUE ORDER BY category,id",
                (rs,n) -> new Product(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("category"),
                        rs.getBigDecimal("price")));

        List<Stay> stays = em.createQuery(
                "SELECT r FROM Reservation r " +
                "WHERE r.primaryGuest.id=:guestId " +
                "AND r.hotel.id=:hotelId " +
                "AND r.status=:status",
                Reservation.class)
                .setParameter("guestId", guestId)
                .setParameter("hotelId", hotelId)
                .setParameter("status",
                        Reservation.Status.CHECKED_IN)
                .getResultList()
                .stream()
                .map(r -> new Stay(
                        r.getId(),
                        r.getRoom().getNumber()))
                .toList();

        return new Overview(
                products, stays, orders(guestId));
    }


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderView create(OrderRequest request) {

        UserAccount account = currentAccount();
        Long guestId = account.getGuest().getId();

        if (request == null
                || request.reservationId() == null
                || request.reservationId() <= 0
                || request.items() == null
                || request.items().isEmpty()
                || request.items().size() > 12
                || request.expectedTotal() == null
                || (!"ROOM".equals(request.deliveryMode())
                    && !"RESTAURANT".equals(request.deliveryMode()))) {

            throw bad("Datele comenzii sunt invalide.");
        }

        Reservation r = reservations
                .findByIdForUpdate(request.reservationId())
                .orElseThrow(this::missing);

        if (!r.getPrimaryGuest().getId().equals(guestId)
                || !r.getHotel().getId().equals(hotelId)) {

            throw missing();
        }

        if (r.getStatus() != Reservation.Status.CHECKED_IN) {
            throw conflict("Comenzile necesita un sejur activ.");
        }

        Room room = r.getRoom();

        if (room.getOperationalStatus()
                == Room.OperationalStatus.RETIRED) {
            throw conflict("Camera nu mai este disponibila.");
        }

        Long pending = db.queryForObject(
                "SELECT COUNT(*) FROM restaurant_orders o " +
                "JOIN tasks t ON t.id=o.task_id " +
                "WHERE o.reservation_id=? " +
                "AND t.status IN ('OPEN','IN_PROGRESS')",
                Long.class,r.getId());

        if (pending != null && pending >= 3) {
            throw conflict("Ai deja 3 comenzi nefinalizate.");
        }

        Map<Long,Integer> quantities = new TreeMap<>();

        int portions = 0;

        for (ItemRequest item : request.items()) {

            if (item == null
                    || item.productId() == null
                    || item.productId() <= 0
                    || item.quantity() == null
                    || item.quantity() < 1
                    || item.quantity() > 10
                    || quantities.putIfAbsent(
                        item.productId(),
                        item.quantity()) != null) {

                throw bad("Produse sau cantitati invalide.");
            }

            portions += item.quantity();
        }

        if (portions > 30) {
            throw bad("Maximum 30 portii per comanda.");
        }

        BigDecimal total = BigDecimal.ZERO;

        List<Line> lines = new ArrayList<>();

        for (var entry : quantities.entrySet()) {

            List<Product> found = db.query(
                    "SELECT * FROM restaurant_products " +
                    "WHERE id=? AND active=TRUE FOR UPDATE",
                    (rs,n) -> new Product(
                            rs.getLong("id"),
                            rs.getString("name"),
                            rs.getString("category"),
                            rs.getBigDecimal("price")),
                    entry.getKey());

            if (found.isEmpty()) {
                throw conflict("Un produs nu mai este disponibil.");
            }

            Product product = found.get(0);

            int quantity = entry.getValue();

            total = total.add(
                    product.price().multiply(
                        BigDecimal.valueOf(quantity)));

            lines.add(new Line(
                    product.id(), product.name(),
                    quantity, product.price()));
        }

        if (total.precision() > 12
                || total.compareTo(request.expectedTotal()) != 0) {

            throw conflict("Pretul s-a modificat. Actualizeaza meniul.");
        }

        StringBuilder description = new StringBuilder();

        description.append(
                "RESTAURANT | Rezervare #")
                .append(r.getId())
                .append(" | ")
                .append("ROOM".equals(request.deliveryMode())
                        ? "Livrare la camera " + room.getNumber()
                        : "Servire la restaurant");

        for (Line line : lines) {

            description.append("\n")
                    .append(line.quantity())
                    .append(" x ")
                    .append(line.name());
        }

        description.append("\nTotal: ")
                .append(total.toPlainString())
                .append(" RON");

        Task task = new Task();

        task.setRoom(room);
        task.setCreatedBy(account);
        task.setTitle("Comanda restaurant - Camera " + room.getNumber());
        task.setDescription(description.toString());

        task.setType(Task.TaskType.GUEST_SERVICE);
        task.setDepartment(Employee.Department.GUEST_SERVICES);
        task.setPriority(Task.Priority.NORMAL);
        task.setStatus(Task.Status.OPEN);
        task.setDueAt(Instant.now().plusSeconds(3600));

        Task saved = tasks.saveAndFlush(task);

        db.update(
                "INSERT INTO restaurant_orders " +
                "(reservation_id,guest_id,task_id,delivery_mode,total_amount) " +
                "VALUES (?,?,?,?,?)",
                r.getId(), guestId, saved.getId(),
                request.deliveryMode(), total);

        Long orderId = db.queryForObject(
                "SELECT id FROM restaurant_orders WHERE task_id=?",
                Long.class,saved.getId());

        for (Line line : lines) {

            db.update(
                    "INSERT INTO restaurant_order_items " +
                    "(order_id,product_id,product_name,quantity,unit_price) " +
                    "VALUES (?,?,?,?,?)",
                    orderId,line.productId(),line.name(),
                    line.quantity(),line.unitPrice());
        }

        List<UserAccount> recipients = em.createQuery(
                "SELECT a FROM UserAccount a " +
                "WHERE a.active=true AND a.employee.active=true " +
                "AND a.employee.hotel.id=:hotelId " +
                "AND a.role IN :roles",
                UserAccount.class)
                .setParameter("hotelId",hotelId)
                .setParameter("roles",List.of(
                        UserAccount.Role.ADMIN,
                        UserAccount.Role.RECEPTIONIST))
                .getResultList();

        String payload = "{\"taskId\":" + saved.getId()
                + ",\"status\":\"OPEN\",\"version\":"
                + saved.getVersion() + "}";

        for (UserAccount recipient : recipients) {

            notifications.createNotification(
                    recipient,"TASK_UPDATED","TASK",
                    saved.getId(),payload);
        }

        return new OrderView(
                orderId,r.getId(),
                request.deliveryMode(),
                total,"OPEN",lines);
    }

}