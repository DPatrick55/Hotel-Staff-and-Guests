package hotelstaffandguests.account;

import hotelstaffandguests.account.dto.AccountCreateRequest;
import hotelstaffandguests.account.dto.AccountUpdateRequest;
import hotelstaffandguests.account.dto.AccountResponse;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.employee.EmployeeRepository;
import hotelstaffandguests.security.SessionInvalidationService;

import java.util.List;
import java.nio.charset.StandardCharsets;

import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserAccountService {

    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionInvalidationService sessionInvalidationService;

    public UserAccountService(
            UserAccountRepository userAccountRepository,
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder,
            SessionInvalidationService sessionInvalidationService) {

        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionInvalidationService = sessionInvalidationService;
    }

    // Creeaza un cont pentru un angajat existent.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @PreAuthorize("hasRole('ADMIN')")
    public AccountResponse create(AccountCreateRequest request) {

        // 1. Validam datele obligatorii.
        if (request == null
                || request.employeeId() == null
                || request.employeeId() <= 0
                || request.username() == null
                || request.username().isBlank()
                || request.username().trim().length() > 80
                || request.password() == null
                || request.password().isBlank()
                || request.role() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele contului sunt invalide."
            );
        }

        // Conturile GUEST sunt create printr-un serviciu separat.
        if (request.role() == UserAccount.Role.GUEST) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rolul GUEST nu poate fi atribuit unui angajat."
            );
        }

        // 2. Verificam lungimea parolei.
        if (request.password().length() < 8
                || request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parola trebuie sa aiba minimum 8 caractere si maximum 72 bytes."
            );
        }

        String username = request.username().trim();

        // 3. Blocam operatiile administrative concurente.
        userAccountRepository.lockAccountsForUpdate();

        // 4. Cautam angajatul.
        Employee employee = employeeRepository
                .findById(request.employeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Angajatul nu exista."
                ));

        // 5. Angajatul trebuie sa fie activ.
        if (!employee.isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul este inactiv."
            );
        }

        // 6. Verificam daca angajatul are deja cont.
        if (userAccountRepository
                .findByEmployee_Id(employee.getId())
                .isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Angajatul are deja un cont."
            );
        }

        // 7. Username-ul trebuie sa fie unic,
        // indiferent daca apartine unui angajat sau unui client.
        if (userAccountRepository
                .findByUsername(username)
                .isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username-ul este deja utilizat."
            );
        }

        // 8. Construim contul angajatului.
        UserAccount account = new UserAccount();

        account.setEmployee(employee);
        account.setGuest(null);
        account.setUsername(username);

        account.setPassword(
                passwordEncoder.encode(request.password())
        );

        account.setRole(request.role());
        account.setActive(true);

        // 9. Salvam contul in MySQL.
        try {

            UserAccount savedAccount =
                    userAccountRepository.saveAndFlush(account);

            return AccountResponse.from(savedAccount);

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Datele contului incalca o constrangere de integritate.",
                    ex
            );
        }
    }

    // Actualizeaza rolul si starea unui cont de angajat.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @PreAuthorize("hasRole('ADMIN')")
    public AccountResponse update(
            Long id,
            AccountUpdateRequest request) {

        // 1. Validam datele.
        if (id == null
                || id <= 0
                || request == null
                || request.role() == null
                || request.active() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rolul si starea contului sunt obligatorii."
            );
        }

        // Nu permitem transformarea unui cont de angajat
        // intr-un cont de client.
        if (request.role() == UserAccount.Role.GUEST) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Un cont de angajat nu poate primi rolul GUEST."
            );
        }

        // 2. Blocam operatiile administrative concurente.
        userAccountRepository.lockAccountsForUpdate();

        // 3. Cautam contul.
        UserAccount account = userAccountRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Contul nu exista."
                ));

        // Conturile clientilor sunt administrate separat.
        if (account.isGuestAccount()
                || account.getEmployee() == null
                || account.getGuest() != null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Acest cont nu apartine unui angajat."
            );
        }

        // 4. Un angajat inactiv nu poate avea cont activ.
        if (request.active()
                && !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Contul unui angajat inactiv nu poate fi activat."
            );
        }

        // 5. Identificam modificarile.
        boolean roleChanged =
                account.getRole() != request.role();

        boolean activeChanged =
                account.isActive() != request.active();

        // Daca datele sunt identice, nu modificam contul.
        if (!roleChanged && !activeChanged) {

            return AccountResponse.from(account);
        }

        // 6. Protejam ultimul administrator activ.
        boolean currentlyActiveAdmin =
                account.isActive()
                        && account.getEmployee().isActive()
                        && account.getRole() == UserAccount.Role.ADMIN;

        boolean removingAdminAccess =
                !request.active()
                        || request.role() != UserAccount.Role.ADMIN;

        if (currentlyActiveAdmin && removingAdminAccess) {

            long activeAdmins =
                    userAccountRepository
                            .countByRoleAndActiveTrueAndEmployee_ActiveTrue(
                                    UserAccount.Role.ADMIN
                            );

            if (activeAdmins <= 1) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Ultimul administrator activ nu poate fi dezactivat sau retrogradat."
                );
            }
        }

        // 7. Actualizam contul.
        account.setRole(request.role());
        account.setActive(request.active());

        try {

            UserAccount savedAccount =
                    userAccountRepository.saveAndFlush(account);

            String username = savedAccount.getUsername();

            // 8. Expiram sesiunile numai dupa COMMIT.
            TransactionSynchronizationManager
                    .registerSynchronization(
                            new TransactionSynchronization() {

                                @Override
                                public void afterCommit() {

                                    sessionInvalidationService
                                            .expireSessionsForUsername(
                                                    username
                                            );
                                }
                            }
                    );

            return AccountResponse.from(savedAccount);

        } catch (DataIntegrityViolationException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Actualizarea contului incalca o constrangere de integritate.",
                    ex
            );
        }
    }

    // Returneaza exclusiv conturile angajatilor,
    // fara parole si fara conturile clientilor.
    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<AccountResponse> findAll() {

        return userAccountRepository
                .findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .filter(account ->
                        !account.isGuestAccount()
                                && account.getEmployee() != null
                                && account.getGuest() == null
                )
                .map(AccountResponse::from)
                .toList();
    }
}