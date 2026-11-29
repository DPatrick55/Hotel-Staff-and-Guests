package hotelstaffandguests.guest;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.reservation.Reservation;
import hotelstaffandguests.reservation.ReservationRepository;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.task.Task;
import hotelstaffandguests.task.TaskRepository;
import hotelstaffandguests.notification.NotificationService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
@PreAuthorize("hasRole('GUEST')")
@Transactional(readOnly = true)
public class GuestHotelService {

    private final UserAccountRepository accounts;
    private final ReservationRepository reservations;
    private final TaskRepository tasks;
    private final NotificationService notifications;

    @PersistenceContext
    private EntityManager em;

    public GuestHotelService(
            UserAccountRepository accounts,
            ReservationRepository reservations,
            TaskRepository tasks,
            NotificationService notifications) {

        this.accounts = accounts;
        this.reservations = reservations;
        this.tasks = tasks;
        this.notifications = notifications;
    }

    public enum ServiceKind {
        CLEANING,
        TOWELS,
        MAINTENANCE,
        ROOM_SERVICE,
        OTHER
    }

    public record ServiceRequest(
            Long reservationId,
            ServiceKind kind,
            String description
    ) {}

    public record Stay(
            Long id,
            String roomNumber
    ) {}

    public record RequestView(
            Long id,
            String title,
            String roomNumber,
            Task.Status status,
            Instant createdAt,
            Instant dueAt,
            Instant completedAt
    ) {}

    public record Overview(
            List<Stay> stays,
            List<RequestView> requests
    ) {}

    private UserAccount currentAccount() {

        var auth = SecurityContextHolder
                .getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        UserAccount account = accounts
                .findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Contul nu exista."
                ));

        if (account.getRole() != UserAccount.Role.GUEST
                || account.getGuest() == null
                || account.getEmployee() != null
                || !account.canAuthenticate()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul clientului este invalid sau inactiv."
            );
        }

        return account;
    }

    private RequestView toView(Task task) {

        return new RequestView(
                task.getId(),
                task.getTitle(),
                task.getRoom().getNumber(),
                task.getStatus(),
                task.getCreatedAt(),
                task.getDueAt(),
                task.getCompletedAt()
        );
    }

    public Overview overview() {

        UserAccount account = currentAccount();

        List<Stay> stays = em.createQuery(
                "SELECT r FROM Reservation r " +
                "WHERE r.primaryGuest.id = :guestId " +
                "AND r.status = :status ORDER BY r.id DESC",
                Reservation.class
        )
        .setParameter("guestId", account.getGuest().getId())
        .setParameter("status", Reservation.Status.CHECKED_IN)
        .getResultList()
        .stream()
        .map(r -> new Stay(r.getId(), r.getRoom().getNumber()))
        .toList();

        List<RequestView> requests = em.createQuery(
                "SELECT t FROM Task t " +
                "WHERE t.createdBy.id = :accountId " +
                "ORDER BY t.id DESC",
                Task.class
        )
        .setParameter("accountId", account.getId())
        .setMaxResults(50)
        .getResultList()
        .stream()
        .map(this::toView)
        .toList();

        return new Overview(stays, requests);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestView create(ServiceRequest request) {

        UserAccount account = currentAccount();

        if (request == null
                || request.reservationId() == null
                || request.reservationId() <= 0
                || request.kind() == null
                || request.description() == null
                || request.description().isBlank()
                || request.description().strip().length() > 1000) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele solicitarii sunt invalide."
            );
        }

        Reservation reservation = reservations
                .findByIdForUpdate(request.reservationId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rezervarea nu exista."
                ));

        if (!reservation.getPrimaryGuest().getId()
                .equals(account.getGuest().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista."
            );
        }

        if (reservation.getStatus()
                != Reservation.Status.CHECKED_IN) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Serviciile necesita un sejur activ."
            );
        }

        Room room = reservation.getRoom();

        if (room.getOperationalStatus()
                == Room.OperationalStatus.RETIRED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu mai este disponibila."
            );
        }

        long pending = em.createQuery(
                "SELECT COUNT(t) FROM Task t " +
                "WHERE t.createdBy.id = :accountId " +
                "AND t.status IN :statuses",
                Long.class
        )
        .setParameter("accountId", account.getId())
        .setParameter("statuses", List.of(
                Task.Status.OPEN,
                Task.Status.IN_PROGRESS
        ))
        .getSingleResult();

        if (pending >= 5) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exista deja 5 solicitari nefinalizate."
            );
        }

        Task.TaskType type = switch (request.kind()) {
            case CLEANING, TOWELS -> Task.TaskType.CLEANING;
            case MAINTENANCE -> Task.TaskType.MAINTENANCE;
            default -> Task.TaskType.GUEST_SERVICE;
        };

        Employee.Department department = switch (type) {
            case CLEANING -> Employee.Department.HOUSEKEEPING;
            case MAINTENANCE -> Employee.Department.MAINTENANCE;
            case GUEST_SERVICE -> Employee.Department.GUEST_SERVICES;
        };

        String title = switch (request.kind()) {
            case CLEANING -> "Curatenie la camera";
            case TOWELS -> "Prosoape si lenjerie";
            case MAINTENANCE -> "Solicitare mentenanta";
            case ROOM_SERVICE -> "Serviciu la camera";
            case OTHER -> "Solicitare client";
        };

        Task task = new Task();

        task.setRoom(room);
        task.setCreatedBy(account);
        task.setTitle(title + " - Camera " + room.getNumber());
        task.setDescription(
                "Solicitare client, rezervare #" +
                reservation.getId() + ": " +
                request.description().strip()
        );

        task.setType(type);
        task.setDepartment(department);
        task.setPriority(Task.Priority.NORMAL);
        task.setStatus(Task.Status.OPEN);
        task.setDueAt(Instant.now().plusSeconds(3600));
        task.setAssignedTo(null);

        Task saved = tasks.saveAndFlush(task);

        List<UserAccount> recipients = em.createQuery(
                "SELECT a FROM UserAccount a " +
                "WHERE a.active = true " +
                "AND a.employee.active = true " +
                "AND a.employee.hotel.id = :hotelId " +
                "AND a.role IN :roles",
                UserAccount.class
        )
        .setParameter("hotelId", room.getHotel().getId())
        .setParameter("roles", List.of(
                UserAccount.Role.ADMIN,
                UserAccount.Role.RECEPTIONIST
        ))
        .getResultList();

        String payload = "{\"taskId\":" + saved.getId()
                + ",\"status\":\"OPEN\""
                + ",\"version\":" + saved.getVersion() + "}";

        for (UserAccount recipient : recipients) {

            notifications.createNotification(
                    recipient,
                    "TASK_UPDATED",
                    "TASK",
                    saved.getId(),
                    payload
            );
        }

        return toView(saved);
    }
}
