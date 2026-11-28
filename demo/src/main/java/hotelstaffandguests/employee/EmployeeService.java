
package hotelstaffandguests.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import hotelstaffandguests.hotel.HotelRepository;
import hotelstaffandguests.employee.dto.EmployeeRequest;
import hotelstaffandguests.hotel.Hotel;
import org.springframework.dao.DataIntegrityViolationException;
import hotelstaffandguests.employee.dto.EmployeeUpdateRequest;
import hotelstaffandguests.account.UserAccountRepository;
import hotelstaffandguests.task.TaskRepository;
import hotelstaffandguests.task.Task;
import hotelstaffandguests.account.UserAccount;
import org.springframework.transaction.annotation.Isolation;
import hotelstaffandguests.security.SessionInvalidationService;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;


@Service
@Transactional(readOnly = true)
public class EmployeeService {





    private final EmployeeRepository employeeRepository;
    private final HotelRepository hotelRepository;
    private final UserAccountRepository userAccountRepository;
    private final TaskRepository taskRepository;
    private final SessionInvalidationService sessionInvalidationService;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            HotelRepository hotelRepository,
            UserAccountRepository userAccountRepository,
            TaskRepository taskRepository,
            SessionInvalidationService sessionInvalidationService
    ) {
        this.employeeRepository = employeeRepository;
        this.hotelRepository = hotelRepository;
        this.userAccountRepository = userAccountRepository;
        this.taskRepository = taskRepository;
        this.sessionInvalidationService = sessionInvalidationService;
    }




    // GET /api/v1/employees
    // Returneaza lista paginata a angajatilor.
    public Page<Employee> findAll(Pageable pageable) {
        return employeeRepository.findAll(pageable);
    }

    // GET /api/v1/employees/{id}
    // Returneaza angajatul sau 404 daca nu exista.
    public Employee findById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Angajatul nu exista."
                ));
    }

    // Creeaza un angajat nou.
    @Transactional
    public Employee create(EmployeeRequest request) {

        if (request.hotelId() == null || request.hotelId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "hotelId este obligatoriu si trebuie sa fie pozitiv."
            );
        }

        if (request.firstName() == null
                || request.firstName().isBlank()
                || request.firstName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Prenumele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.lastName() == null
                || request.lastName().isBlank()
                || request.lastName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.email() == null
                || request.email().isBlank()
                || request.email().trim().length() > 254
                || !request.email().trim().matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adresa de email este obligatorie si trebuie sa fie valida."
            );
        }

        if (request.phone() == null
                || request.phone().isBlank()
                || request.phone().trim().length() > 30) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefonul este obligatoriu si trebuie sa aiba maximum 30 de caractere."
            );
        }

        if (request.department() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Departamentul este obligatoriu."
            );
        }

        Hotel hotel = hotelRepository.findById(request.hotelId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Hotelul nu exista."
                ));

        Employee employee = new Employee();
        employee.setHotel(hotel);
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(request.email().trim());
        employee.setPhone(request.phone().trim());
        employee.setDepartment(request.department());

        try {
            return employeeRepository.saveAndFlush(employee);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Datele angajatului incalca o constrangere de integritate.",
                    ex
            );
        }
    }

    // Actualizeaza datele unui angajat existent.

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Employee update(Long id, EmployeeUpdateRequest request) {

        userAccountRepository.lockAccountsForUpdate();

        Employee employee = findById(id);



        if (request.firstName() == null
                || request.firstName().isBlank()
                || request.firstName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Prenumele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.lastName() == null
                || request.lastName().isBlank()
                || request.lastName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.email() == null
                || request.email().isBlank()
                || request.email().trim().length() > 254
                || !request.email().trim().matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adresa de email este obligatorie si trebuie sa fie valida."
            );
        }

        if (request.phone() == null
                || request.phone().isBlank()
                || request.phone().trim().length() > 30) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefonul este obligatoriu si trebuie sa aiba maximum 30 de caractere."
            );
        }

        if (request.department() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Departamentul este obligatoriu."
            );
        }

        // Blocam temporar schimbarea starii active
        // pana implementam regulile pentru conturi si sarcini.

        if (request.active() != null
                && request.active() != employee.isActive()) {

            if (!request.active()
                    && taskRepository.existsByAssignedTo_IdAndStatusIn(
                    employee.getId(),
                    java.util.List.of(
                            Task.Status.OPEN,
                            Task.Status.IN_PROGRESS
                    )
            )) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Angajatul are sarcini deschise care trebuie realocate."
                );
            }

            // Nu permitem dezactivarea ultimului ADMIN activ.
            if (!request.active()) {
                userAccountRepository
                        .findByEmployee_Id(employee.getId())
                        .ifPresent(account -> {

                            if (account.isActive()
                                    && account.getRole() == UserAccount.Role.ADMIN
                                    && userAccountRepository
                                    .countByRoleAndActiveTrueAndEmployee_ActiveTrue(
                                            UserAccount.Role.ADMIN
                                    ) <= 1) {

                                throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Ultimul administrator activ nu poate fi dezactivat."
                                );
                            }
                        });
            }

            // Protectie temporara pana implementam
            // verificarea contului si invalidarea sesiunilor.

            if (!request.active()) {

                // Dezactivam contul asociat, daca exista.
                userAccountRepository
                        .findByEmployee_Id(employee.getId())
                        .ifPresent(account -> {

                            account.setActive(false);

                            String username = account.getUsername();

                            // Expiram sesiunile doar dupa salvarea
                            // cu succes a tranzactiei in MySQL.
                            TransactionSynchronizationManager
                                    .registerSynchronization(
                                            new TransactionSynchronization() {
                                                @Override
                                                public void afterCommit() {
                                                    sessionInvalidationService
                                                            .expireSessionsForUsername(username);
                                                }
                                            }
                                    );
                        });

                // Dezactivam angajatul.
                employee.setActive(false);

            } else {
                // Reactivarea va fi tratata separat.
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Reactivarea angajatului nu este implementata."
                );
            }

        }


        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(request.email().trim());
        employee.setPhone(request.phone().trim());
        employee.setDepartment(request.department());

        try {
            return employeeRepository.saveAndFlush(employee);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Datele angajatului incalca o constrangere de integritate.",
                    ex
            );
        }
    }

    // Sterge un angajat numai daca nu este referit
    // de conturi sau alte inregistrari din baza de date.

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {

        userAccountRepository.lockAccountsForUpdate();

        // Returneaza 404 daca angajatul nu exista.
        Employee employee = findById(id);


        // Nu stergem angajati care au cont asociat.
        if (userAccountRepository
                .findByEmployee_Id(id)
                .isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul are un cont de autentificare asociat."
            );
        }

        try {
            employeeRepository.delete(employee);

            // Fortam verificarea constrangerilor MySQL
            // inainte ca metoda sa se termine.
            employeeRepository.flush();

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul este referit de alte inregistrari.",
                    ex
            );
        }
    }

}
