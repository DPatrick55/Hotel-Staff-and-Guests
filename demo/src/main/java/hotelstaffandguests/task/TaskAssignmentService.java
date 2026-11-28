package hotelstaffandguests.task;

import hotelstaffandguests.employee.Employee;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.notification.NotificationService;

import java.util.List;
import java.util.Optional;

@Service
public class TaskAssignmentService {

    private final TaskRepository taskRepository;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager entityManager;


    public TaskAssignmentService(
            TaskRepository taskRepository,
            NotificationService notificationService) {

        this.taskRepository = taskRepository;
        this.notificationService = notificationService;
    }


    @Transactional
    public Task assign(
            Long taskId,
            Long employeeId,
            Long expectedVersion) {

        // 1. Verificam datele obligatorii.
        if (employeeId == null || expectedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Angajatul si versiunea sunt obligatorii."
            );
        }

        // 2. Blocam sarcina.
        Optional<Task> optionalTask =
                taskRepository.findByIdForUpdate(taskId);

        if (optionalTask.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Sarcina nu exista."
            );
        }

        Task task = optionalTask.get();

        // 3. Verificam versiunea.
        if (!expectedVersion.equals(task.getVersion())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina a fost modificata intre timp."
            );
        }

        // 4. Putem atribui doar sarcini OPEN.
        if (task.getStatus() != Task.Status.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Doar sarcinile OPEN pot fi atribuite."
            );
        }

        // 5. Cautam angajatul activ
        // din departamentul potrivit.
        List<Employee> employees =
                entityManager.createQuery(
                                "SELECT e FROM Employee e " +
                                        "WHERE e.id = :employeeId " +
                                        "AND e.active = true " +
                                        "AND e.department = :department",
                                Employee.class
                        )
                        .setParameter("employeeId", employeeId)
                        .setParameter("department", task.getDepartment())
                        .getResultList();

        if (employees.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajat inactiv, inexistent " +
                            "sau departament incompatibil."
            );
        }

        Employee employee = employees.get(0);

        // 6. Angajatul si camera trebuie sa fie
        // din acelasi hotel.
        if (!employee.getHotel().getId().equals(
                task.getRoom().getHotel().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul si camera apartin unor hoteluri diferite."
            );
        }

        // 7. Daca sarcina este deja atribuita
        // aceluiasi angajat, nu duplicam notificarea.
        if (task.getAssignedTo() != null
                && task.getAssignedTo().getId()
                .equals(employee.getId())) {

            return task;
        }

        // 8. Gasim contul activ al angajatului.
        List<UserAccount> accounts =
                entityManager.createQuery(
                                "SELECT a FROM UserAccount a " +
                                        "WHERE a.employee.id = :employeeId " +
                                        "AND a.active = true",
                                UserAccount.class
                        )
                        .setParameter("employeeId", employeeId)
                        .getResultList();

        if (accounts.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul nu are un cont activ."
            );
        }

        UserAccount recipient = accounts.get(0);

        // 9. Retinem vechiul responsabil
        // inainte de realocarea sarcinii.
        Employee previousEmployee = task.getAssignedTo();

        // 10. Atribuim sarcina.
        task.setAssignedTo(employee);

        Task savedTask = taskRepository.saveAndFlush(task);

        // 11. Pregatim informatiile notificarii.
        String payloadJson =
                "{\"taskId\":" + savedTask.getId() +
                        ",\"version\":" + savedTask.getVersion() +
                        "}";

        // 12. Salvam notificarea pentru noul responsabil.
        notificationService.createNotification(
                recipient,
                "TASK_ASSIGNED",
                "TASK",
                savedTask.getId(),
                payloadJson
        );

        // 13. Daca sarcina a fost realocata,
        // notificam si vechiul responsabil.
        if (previousEmployee != null
                && !previousEmployee.getId()
                .equals(employee.getId())) {

            List<UserAccount> previousAccounts =
                    entityManager.createQuery(
                                    "SELECT a FROM UserAccount a " +
                                            "WHERE a.employee.id = :employeeId " +
                                            "AND a.active = true",
                                    UserAccount.class
                            )
                            .setParameter(
                                    "employeeId",
                                    previousEmployee.getId()
                            )
                            .getResultList();

            for (UserAccount previousRecipient : previousAccounts) {

                notificationService.createNotification(
                        previousRecipient,
                        "TASK_ASSIGNED",
                        "TASK",
                        savedTask.getId(),
                        payloadJson
                );
            }
        }

        // Sarcina si toate notificarile sunt salvate
        // in aceeasi tranzactie.
        return savedTask;
    }
}