
package hotelstaffandguests.task;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import hotelstaffandguests.task.dto.TaskUpdateRequest;
import org.springframework.dao.DataIntegrityViolationException;
import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.employee.EmployeeRepository;

import hotelstaffandguests.notification.NotificationService;
import hotelstaffandguests.task.dto.TaskAssignRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;

import hotelstaffandguests.task.dto.TaskCreateRequest;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.employee.Employee;

import java.time.Instant;


import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserAccountRepository userAccountRepository;

    private final RoomRepository roomRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager entityManager;




    public TaskService(
            TaskRepository taskRepository,
            UserAccountRepository userAccountRepository,
            RoomRepository roomRepository,
            EmployeeRepository employeeRepository,
            NotificationService notificationService
    ) {
        this.taskRepository = taskRepository;
        this.userAccountRepository = userAccountRepository;
        this.roomRepository = roomRepository;
        this.employeeRepository = employeeRepository;
        this.notificationService = notificationService;
    }


    // Returneaza lista paginata a sarcinilor.
    public Page<Task> findAll(Pageable pageable) {
        return findAll(pageable, null, null);
    }

    public Page<Task> findAll(
            Pageable pageable,
            Task.Status status,
            Task.Priority priority) {

        // Identificam utilizatorul autentificat.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        String username = authentication.getName();

        // Cautam contul in baza de date.
        Optional<UserAccount> accountOptional =
                userAccountRepository.findByUsername(username);

        if (accountOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul nu exista."
            );
        }

        UserAccount account = accountOptional.get();

        // Contul si angajatul trebuie sa fie activi.
        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        // Administratorul si receptionerul vad toate sarcinile.
        if (account.getRole() == UserAccount.Role.ADMIN
                || account.getRole() == UserAccount.Role.RECEPTIONIST) {

            if (status == null && priority == null) {
                return taskRepository.findAll(pageable);
            }

            return taskRepository.findAllFiltered(
                    status,
                    priority,
                    pageable
            );
        }

        // STAFF vede doar sarcinile proprii.
        if (account.getRole() == UserAccount.Role.STAFF) {

            Long employeeId = account.getEmployee().getId();

            if (status == null && priority == null) {
                return taskRepository.findByAssignedTo_Id(
                        employeeId,
                        pageable
                );
            }

            return taskRepository.findAssignedFiltered(
                    employeeId,
                    status,
                    priority,
                    pageable
            );
        }

        // Orice alt rol este respins.
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Nu ai permisiunea de a vedea sarcinile."
        );
    }

    // Creeaza o sarcina noua.
    @Transactional
    public Task create(TaskCreateRequest request) {

        // Verificam campurile obligatorii.
        if (request == null
                || request.getRoomId() == null
                || request.getTitle() == null
                || request.getTitle().isBlank()
                || request.getTitle().length() > 150
                || request.getDescription() == null
                || request.getDescription().isBlank()
                || request.getType() == null
                || request.getDepartment() == null
                || request.getPriority() == null
                || request.getDueAt() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele sarcinii sunt invalide."
            );
        }

        // Verificam camera.
        Optional<Room> roomOptional =
                roomRepository.findById(request.getRoomId());

        if (roomOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista."
            );
        }

        Room room = roomOptional.get();

        // Identificam utilizatorul autentificat.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        Optional<UserAccount> accountOptional =
                userAccountRepository.findByUsername(
                        authentication.getName()
                );

        if (accountOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul nu exista."
            );
        }

        UserAccount account = accountOptional.get();

        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        // Numai ADMIN si RECEPTIONIST pot crea sarcini.
        if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole() != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu ai permisiunea de a crea sarcini."
            );
        }

        // Verificam angajatul responsabil, daca a fost trimis.
        Employee employee = null;

        if (request.getAssignedToId() != null) {

            Optional<Employee> employeeOptional =
                    employeeRepository.findById(
                            request.getAssignedToId()
                    );

            if (employeeOptional.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Angajatul nu exista."
                );
            }

            employee = employeeOptional.get();

            if (!employee.isActive()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Angajatul este inactiv."
                );
            }

            if (employee.getDepartment()
                    != request.getDepartment()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Departamentul angajatului nu corespunde."
                );
            }

            if (!employee.getHotel().getId()
                    .equals(room.getHotel().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Angajatul si camera apartin unor hoteluri diferite."
                );
            }
        }

        // Construim sarcina.
        Task task = new Task();

        task.setRoom(room);
        task.setAssignedTo(employee);
        task.setCreatedBy(account);

        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());

        task.setType(request.getType());
        task.setDepartment(request.getDepartment());
        task.setPriority(request.getPriority());

        task.setStatus(Task.Status.OPEN);
        task.setDueAt(request.getDueAt());

        task.setStatus(Task.Status.OPEN);
        task.setDueAt(request.getDueAt());

    // Salvam sarcina in MySQL.
        return taskRepository.saveAndFlush(task);

    }

    // Cauta o sarcina dupa ID.
    public Task findById(Long id) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        // Cautam contul autentificat.
        Optional<UserAccount> accountOptional =
                userAccountRepository.findByUsername(
                        authentication.getName()
                );

        if (accountOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul nu exista."
            );
        }

        UserAccount account = accountOptional.get();

        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        // Cautam sarcina in baza de date.
        Optional<Task> taskOptional =
                taskRepository.findById(id);

        if (taskOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Sarcina nu exista."
            );
        }

        Task task = taskOptional.get();

        // STAFF poate vedea numai sarcinile proprii.
        if (account.getRole() == UserAccount.Role.STAFF) {

            if (task.getAssignedTo() == null) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sarcina nu exista."
                );
            }

            Long assignedEmployeeId =
                    task.getAssignedTo().getId();

            Long currentEmployeeId =
                    account.getEmployee().getId();

            if (!assignedEmployeeId.equals(currentEmployeeId)) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sarcina nu exista."
                );
            }
        } else if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole() != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Acces interzis."
            );
        }

        return task;
    }

    // Modifica datele unei sarcini existente.
    @Transactional
    public Task update(Long id, TaskUpdateRequest request) {

        // Verificam datele primite.
        if (request == null
                || request.getRoomId() == null
                || request.getTitle() == null
                || request.getTitle().isBlank()
                || request.getTitle().length() > 150
                || request.getDescription() == null
                || request.getDescription().isBlank()
                || request.getType() == null
                || request.getDepartment() == null
                || request.getPriority() == null
                || request.getDueAt() == null
                || request.getExpectedVersion() == null
                || request.getExpectedVersion() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele sarcinii sunt invalide."
            );
        }

        // Verificam utilizatorul autentificat.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        Optional<UserAccount> accountOptional =
                userAccountRepository.findByUsername(
                        authentication.getName()
                );

        if (accountOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul nu exista."
            );
        }

        UserAccount account = accountOptional.get();

        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        // Numai ADMIN si RECEPTIONIST pot modifica sarcini.
        if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole() != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu ai permisiunea de a modifica sarcini."
            );
        }

        // Cautam sarcina.
        Optional<Task> taskOptional = taskRepository.findById(id);

        if (taskOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Sarcina nu exista."
            );
        }

        Task task = taskOptional.get();

        if (task.getCreatedBy() != null
                && task.getCreatedBy().getGuest() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Solicitarile clientilor nu pot fi editate sau sterse."
            );
        }


        // Verificam versiunea pentru a evita suprascrierea.
        if (!task.getVersion().equals(
                request.getExpectedVersion())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina a fost modificata intre timp."
            );
        }

        // Verificam camera.
        Optional<Room> roomOptional =
                roomRepository.findById(request.getRoomId());

        if (roomOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista."
            );
        }

        Room room = roomOptional.get();

        // Sarcina automata nu poate schimba camera sau tipul.
        if (task.getSourceReservation() != null) {

            if (!task.getRoom().getId().equals(room.getId())
                    || task.getType() != request.getType()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Camera si tipul sarcinii automate nu pot fi modificate."
                );
            }
        }

        // Daca sarcina este alocata, departamentul
        // trebuie sa corespunda angajatului.
        if (task.getAssignedTo() != null) {

            Employee employee = task.getAssignedTo();

            if (employee.getDepartment()
                    != request.getDepartment()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Departamentul angajatului nu corespunde."
                );
            }

            // Angajatul si camera trebuie sa fie la acelasi hotel.
            if (!employee.getHotel().getId()
                    .equals(room.getHotel().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Angajatul si camera apartin unor hoteluri diferite."
                );
            }
        }

        // Actualizam doar campurile permise.
        task.setRoom(room);
        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());
        task.setType(request.getType());
        task.setDepartment(request.getDepartment());
        task.setPriority(request.getPriority());
        task.setDueAt(request.getDueAt());

        // Nu modificam status sau assignedTo.
        // Hibernate actualizeaza automat campul version.
        return taskRepository.saveAndFlush(task);
    }

    // Sterge o sarcina numai daca respecta regulile de integritate.
    @Transactional
    public void delete(Long id) {

        // Identificam utilizatorul autentificat.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        Optional<UserAccount> accountOptional =
                userAccountRepository.findByUsername(
                        authentication.getName()
                );

        if (accountOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul nu exista."
            );
        }

        UserAccount account = accountOptional.get();

        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        // Numai ADMIN si RECEPTIONIST pot sterge sarcini.
        if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole() != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu ai permisiunea de a sterge sarcini."
            );
        }

        // Cautam sarcina.
        Optional<Task> taskOptional = taskRepository.findById(id);

        if (taskOptional.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Sarcina nu exista."
            );
        }

        Task task = taskOptional.get();

        if (task.getCreatedBy() != null
                && task.getCreatedBy().getGuest() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Solicitarile clientilor nu pot fi editate sau sterse."
            );
        }


        // Verificam daca sarcina poate fi stearsa.
        if (task.getStatus() != Task.Status.OPEN
                || task.getAssignedTo() != null
                || task.getSourceReservation() != null
                || task.getAiInteraction() != null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina nu poate fi stearsa."
            );
        }

        // Stergem sarcina si verificam constrangerile MySQL.
        try {
            taskRepository.delete(task);
            taskRepository.flush();

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina este referita de alte inregistrari.",
                    ex
            );
        }
    }

    @Transactional
    public Task assign(Long id, TaskAssignRequest request) {

        // 1. Validam cererea.
        if (request == null
                || request.getEmployeeId() == null
                || request.getExpectedVersion() == null
                || request.getExpectedVersion() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele pentru atribuire sunt invalide."
            );
        }

        // 2. Verificam utilizatorul autentificat.
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        UserAccount account = userAccountRepository
                .findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Contul nu exista."
                ));

        if (!account.isActive()
                || account.getEmployee() == null
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul este inactiv."
            );
        }

        if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole() != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu ai permisiunea de a atribui sarcini."
            );
        }

        // 3. Cautam sarcina.
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sarcina nu exista."
                ));

        // 4. Verificam versiunea.
        if (!task.getVersion().equals(
                request.getExpectedVersion())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sarcina a fost modificata intre timp."
            );
        }

        // 5. Numai sarcinile OPEN pot fi atribuite.
        if (task.getStatus() != Task.Status.OPEN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Numai sarcinile OPEN pot fi atribuite."
            );
        }

        // 6. Cautam angajatul.
        Employee employee = employeeRepository
                .findById(request.getEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Angajatul nu exista."
                ));

        if (!employee.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul este inactiv."
            );
        }

        // 7. Departamentul trebuie sa corespunda.
        if (employee.getDepartment() != task.getDepartment()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Departamentul angajatului nu corespunde."
            );
        }

        // 8. Angajatul si camera trebuie sa apartina
        // aceluiasi hotel.
        if (!employee.getHotel().getId().equals(
                task.getRoom().getHotel().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul si camera apartin unor hoteluri diferite."
            );
        }

        // 9. Evitam o notificare duplicata pentru
        // atribuirea identica.
        if (task.getAssignedTo() != null
                && task.getAssignedTo().getId()
                .equals(employee.getId())) {
            return task;
        }

        // 10. Identificam contul angajatului.
        List<UserAccount> accounts = entityManager
                .createQuery(
                        "SELECT a FROM UserAccount a " +
                                "WHERE a.employee.id = :employeeId",
                        UserAccount.class
                )
                .setParameter("employeeId", employee.getId())
                .getResultList();

        UserAccount recipient = accounts.stream()
                .filter(a -> a.isActive()
                        && a.getEmployee() != null
                        && a.getEmployee().isActive())
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Angajatul nu are un cont activ pentru notificari."
                ));

        // 11. Atribuim sarcina.
        task.setAssignedTo(employee);

        Task savedTask = taskRepository.saveAndFlush(task);

        // 12. Construim notificarea.
        String payloadJson =
                "{\"taskId\":" + savedTask.getId() +
                        ",\"version\":" + savedTask.getVersion() +
                        "}";

        notificationService.createNotification(
                recipient,
                "TASK_ASSIGNED",
                "TASK",
                savedTask.getId(),
                payloadJson
        );

        // Sarcina si notificarea se salveaza
        // in aceeasi tranzactie.
        return savedTask;
    }

}
