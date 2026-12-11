
package hotelstaffandguests.task;

import hotelstaffandguests.room.Room;
import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.notification.NotificationService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class TaskStatusService {

    private final TaskRepository taskRepository;
    private final RoomRepository roomRepository;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager entityManager;

    public TaskStatusService(
            TaskRepository taskRepository,
            RoomRepository roomRepository,
            NotificationService notificationService) {

        this.taskRepository = taskRepository;
        this.roomRepository = roomRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Task updateStatus(
            Long taskId,
            Task.Status newStatus,
            Long expectedVersion) {

        if (newStatus == null || expectedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Statusul si versiunea sunt obligatorii."
            );
        }

        // 1. Blocam sarcina.
        Optional<Task> optionalTask =
                taskRepository.findByIdForUpdate(taskId);

        if (optionalTask.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Sarcina nu exista."
            );
        }

        Task task = optionalTask.get();

        // 2. Verificam cine modifica sarcina.
        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificare obligatorie."
            );
        }

        boolean privileged = false;
        boolean staff = false;

        for (GrantedAuthority authority :
                authentication.getAuthorities()) {

            String role = authority.getAuthority();

            if ("ROLE_ADMIN".equals(role)
                    || "ROLE_RECEPTIONIST".equals(role)) {
                privileged = true;
            }

            if ("ROLE_STAFF".equals(role)) {
                staff = true;
            }
        }

        if (!privileged && !staff) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu aveti permisiunea necesara."
            );
        }

        // STAFF poate modifica doar sarcina proprie.
        if (!privileged) {

            List<?> employeeIds =
                    entityManager.createNativeQuery(
                                    "SELECT employee_id FROM user_accounts "
                                            + "WHERE username = :username"
                            )
                            .setParameter(
                                    "username",
                                    authentication.getName()
                            )
                            .getResultList();

            if (employeeIds.isEmpty()
                    || task.getAssignedTo() == null) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Sarcina nu va este atribuita."
                );
            }

            Number employeeId =
                    (Number) employeeIds.get(0);

            if (!task.getAssignedTo().getId()
                    .equals(employeeId.longValue())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Sarcina nu va este atribuita."
                );
            }
        }

        // 3. Controlul versiunii.
        if (!expectedVersion.equals(task.getVersion())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina a fost modificata intre timp."
            );
        }

        Task.Status currentStatus = task.getStatus();

        // 4. Validam tranzitia.
        boolean allowed = false;

        if (currentStatus == Task.Status.OPEN) {

            if (newStatus == Task.Status.IN_PROGRESS) {
                allowed = true;
            }

            if (newStatus == Task.Status.CANCELLED
                    && task.getSourceReservation() == null) {  //utilizatorul nu are rezervare
                allowed = true;
            }
        }

        if (currentStatus == Task.Status.IN_PROGRESS
                && newStatus == Task.Status.DONE) {
            allowed = true;
        }

        if (!allowed) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tranzitie de status nepermisa."
            );
        }

        // 5. Actualizam sarcina.
        task.setStatus(newStatus);

        if (newStatus == Task.Status.DONE) {
            task.setCompletedAt(Instant.now());
        }

        // 6. Actualizam camera pentru sarcinile
        // automate de curatenie.
        boolean automaticCleaning =
                task.getType() == Task.TaskType.CLEANING
                        && task.getSourceReservation() != null;  //task ul este generat de o rezervare dupa check out

        if (automaticCleaning
                && (newStatus == Task.Status.IN_PROGRESS
                || newStatus == Task.Status.DONE)) { //e vorba de un test automat de curatenie SI acel task este in progres sau este gata deja

            Optional<Room> optionalRoom =
                    roomRepository.findByIdForUpdate(
                            task.getRoom().getId()
                    );

            if (optionalRoom.isEmpty()) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Camera nu exista."
                );
            }

            Room room = optionalRoom.get();

            // Curatenia a inceput.
            if (newStatus == Task.Status.IN_PROGRESS) {

                room.setCleaningStatus(
                        Room.CleaningStatus.CLEANING
                );
            }

            // Curatenia a fost finalizata.
            if (newStatus == Task.Status.DONE) {

                room.setCleaningStatus(
                        Room.CleaningStatus.CLEAN
                );
            }

            roomRepository.save(room);
        }

        // 7. Salvam sarcina si obtinem noua versiune.
        Task savedTask = taskRepository.saveAndFlush(task);

        // 8. Identificam angajatul responsabil.
        Long assignedEmployeeId =
                savedTask.getAssignedTo() != null
                        ? savedTask.getAssignedTo().getId()
                        : null;

        // 9. Identificam destinatarii activi.
        List<UserAccount> recipients =
                entityManager.createQuery(
                                "SELECT a FROM UserAccount a " +
                                        "WHERE a.active = true " +
                                        "AND a.employee.active = true " +
                                        "AND (a.role IN :roles " +
                                        "OR a.employee.id = :employeeId)",
                                UserAccount.class
                        )
                        .setParameter("roles", List.of(
                                UserAccount.Role.ADMIN,
                                UserAccount.Role.RECEPTIONIST
                        ))
                        .setParameter(
                                "employeeId",
                                assignedEmployeeId
                        )
                        .getResultList();

        // 10. Construim continutul notificarii.
        String payloadJson =
                "{\"taskId\":" + savedTask.getId()
                        + ",\"status\":\""
                        + savedTask.getStatus().name()
                        + "\",\"version\":"
                        + savedTask.getVersion()
                        + "}";

        // 11. Generam notificarile.
        for (UserAccount recipient : recipients) {

            notificationService.createNotification(
                    recipient,
                    "TASK_UPDATED",
                    "TASK",
                    savedTask.getId(),
                    payloadJson
            );
        }

        return savedTask;
    }
}
