package hotelstaffandguests.account;

import hotelstaffandguests.guest.Guest;
import hotelstaffandguests.guest.GuestRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "bootstrap.enabled=false")
@Transactional(isolation = Isolation.READ_COMMITTED)
class GuestAccountServiceTest {

    @Autowired
    private GuestAccountService guestAccountService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private GuestRepository guestRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String VALID_PASSWORD =
            "GuestTest2026!";

    // Generam un username unic pentru fiecare test.
    private String uniqueUsername() {
        return "guest.test." + UUID.randomUUID();
    }

    // Metoda auxiliara pentru inregistrarea unui client valid.
    private GuestAccountService.RegistrationResponse registerGuest(
            String username
    ) {

        return guestAccountService.register(
                "Andrei",
                "Test",
                "guest.test@example.com",
                "0755123456",
                username,
                VALID_PASSWORD
        );
    }

    // TEST 1 - Inregistrarea corecta a unui client.
    @Test
    void shouldRegisterGuestSuccessfully() {

        String username = uniqueUsername();

        var response = registerGuest(username);

        assertNotNull(response);
        assertNotNull(response.accountId());
        assertNotNull(response.guestId());

        assertEquals(username, response.username());
        assertEquals("GUEST", response.role());
        assertEquals("Andrei", response.firstName());
        assertEquals("Test", response.lastName());

        UserAccount account = userAccountRepository
                .findByUsername(username)
                .orElseThrow();

        Guest guest = guestRepository
                .findById(response.guestId())
                .orElseThrow();

        assertEquals(UserAccount.Role.GUEST, account.getRole());

        assertNull(account.getEmployee());
        assertNotNull(account.getGuest());

        assertEquals(
                guest.getId(),
                account.getGuest().getId()
        );

        assertTrue(account.isActive());
        assertTrue(guest.isActive());
        assertTrue(account.canAuthenticate());
    }

    // TEST 2 - Verificarea securizarii parolei.
    @Test
    void shouldEncodeGuestPasswordWithBCrypt() {

        String username = uniqueUsername();

        registerGuest(username);

        UserAccount account = userAccountRepository
                .findByUsername(username)
                .orElseThrow();

        assertNotEquals(
                VALID_PASSWORD,
                account.getPassword()
        );

        assertTrue(
                account.getPassword().startsWith("{bcrypt}")
        );

        assertTrue(
                passwordEncoder.matches(
                        VALID_PASSWORD,
                        account.getPassword()
                )
        );

        assertFalse(
                passwordEncoder.matches(
                        "ParolaGresita",
                        account.getPassword()
                )
        );
    }

    // TEST 3 - Prevenirea username-urilor duplicate.
    @Test
    void shouldRejectDuplicateUsername() {

        String username = uniqueUsername();

        registerGuest(username);

        long accountCount =
                userAccountRepository.count();

        long guestCount =
                guestRepository.count();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> registerGuest(username)
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(
                accountCount,
                userAccountRepository.count()
        );

        assertEquals(
                guestCount,
                guestRepository.count()
        );
    }

    // TEST 4 - Respingerea numelui invalid.
    @Test
    void shouldRejectInvalidName() {

        String username = uniqueUsername();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "",
                                "Test",
                                "guest.test@example.com",
                                "0755123456",
                                username,
                                VALID_PASSWORD
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }

    // TEST 5 - Respingerea adresei de e-mail invalide.
    @Test
    void shouldRejectInvalidEmail() {

        String username = uniqueUsername();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "Andrei",
                                "Test",
                                "email-invalid",
                                "0755123456",
                                username,
                                VALID_PASSWORD
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }

    // TEST 6 - Respingerea numarului de telefon invalid.
    @Test
    void shouldRejectInvalidPhone() {

        String username = uniqueUsername();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "Andrei",
                                "Test",
                                "guest.test@example.com",
                                "abc123",
                                username,
                                VALID_PASSWORD
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }

    // TEST 7 - Respingerea username-ului invalid.
    @Test
    void shouldRejectInvalidUsername() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "Andrei",
                                "Test",
                                "guest.test@example.com",
                                "0755123456",
                                "a",
                                VALID_PASSWORD
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    // TEST 8 - Respingerea parolelor prea scurte.
    @Test
    void shouldRejectShortPassword() {

        String username = uniqueUsername();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "Andrei",
                                "Test",
                                "guest.test@example.com",
                                "0755123456",
                                username,
                                "123"
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }

    // TEST 9 - Respingerea parolelor care depasesc
    // limita de 72 bytes pentru BCrypt.
    @Test
    void shouldRejectPasswordLongerThan72Bytes() {

        String username = uniqueUsername();

        String invalidPassword = "a".repeat(73);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> guestAccountService.register(
                                "Andrei",
                                "Test",
                                "guest.test@example.com",
                                "0755123456",
                                username,
                                invalidPassword
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }

    // TEST 10 - Verificarea rollback-ului tranzactional.
    @Test
    void shouldRollbackGuestAndAccountTogether() {

        String username = uniqueUsername();

        var response = registerGuest(username);

        Long accountId = response.accountId();
        Long guestId = response.guestId();

        assertTrue(
                userAccountRepository.existsById(accountId)
        );

        assertTrue(
                guestRepository.existsById(guestId)
        );

        // Anulam tranzactia.
        TestTransaction.flagForRollback();
        TestTransaction.end();

        // Verificam daca ambele inregistrari au fost anulate.
        assertFalse(
                userAccountRepository.existsById(accountId)
        );

        assertFalse(
                guestRepository.existsById(guestId)
        );

        assertFalse(
                userAccountRepository.existsByUsername(username)
        );
    }
}