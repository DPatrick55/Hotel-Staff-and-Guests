package hotelstaffandguests.account;

import hotelstaffandguests.guest.Guest;
import hotelstaffandguests.guest.GuestRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Service
public class GuestAccountService {

    private final GuestRepository guestRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public GuestAccountService(
            GuestRepository guestRepository,
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.guestRepository = guestRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Raspunsul returnat dupa inregistrarea clientului.
    public record RegistrationResponse(
            Long accountId,
            Long guestId,
            String username,
            String firstName,
            String lastName,
            String role
    ) {
    }

    // Inregistreaza un client si creeaza contul GUEST.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RegistrationResponse register(
            String firstName,
            String lastName,
            String email,
            String phone,
            String username,
            String password
    ) {

        // 1. Normalizam datele introduse.
        firstName = normalize(firstName);
        lastName = normalize(lastName);
        email = normalize(email);
        phone = normalize(phone);
        username = normalize(username);

        // 2. Validam numele si prenumele.
        if (firstName.isBlank()
                || firstName.length() > 100
                || lastName.isBlank()
                || lastName.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele si prenumele sunt obligatorii."
            );
        }

        // 3. Validam adresa de e-mail.
        if (email.isBlank()
                || email.length() > 254
                || !email.matches(
                "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Adresa de e-mail este invalida."
            );
        }

        // 4. Validam numarul de telefon.
        if (phone.isBlank()
                || phone.length() > 30
                || !phone.matches("[+0-9() .-]{7,30}")
                || phone.replaceAll("\\D", "").length() < 7) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul de telefon este invalid."
            );
        }

        // 5. Validam username-ul.
        if (!username.matches("[a-zA-Z0-9._-]{3,80}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Username-ul trebuie sa contina intre 3 si 80 de caractere valide."
            );
        }

        // 6. Validam parola.
        if (password == null
                || password.isBlank()
                || password.length() < 8
                || password.getBytes(
                StandardCharsets.UTF_8
        ).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parola trebuie sa aiba minimum 8 caractere si maximum 72 bytes."
            );
        }

        // 7. Verificam unicitatea username-ului.
        if (userAccountRepository.existsByUsername(username)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username-ul este deja utilizat."
            );
        }

        // 8. Generam hash-ul BCrypt al parolei.
        String encodedPassword =
                passwordEncoder.encode(password);

        // 9. Construim profilul clientului.
        Guest guest = new Guest();

        guest.setFirstName(firstName);
        guest.setLastName(lastName);
        guest.setEmail(email);
        guest.setPhone(phone);
        guest.setActive(true);

        try {

            // 10. Salvam clientul in tabela guests.
            Guest savedGuest =
                    guestRepository.saveAndFlush(guest);

            // 11. Construim contul de autentificare.
            UserAccount account = new UserAccount();

            account.setEmployee(null);
            account.setGuest(savedGuest);

            account.setUsername(username);
            account.setPassword(encodedPassword);

            // Rolul este stabilit exclusiv de backend.
            account.setRole(UserAccount.Role.GUEST);

            account.setActive(true);

            // 12. Salvam contul in tabela user_accounts.
            UserAccount savedAccount =
                    userAccountRepository.saveAndFlush(account);

            // 13. Returnam datele fara parola.
            return new RegistrationResponse(
                    savedAccount.getId(),
                    savedGuest.getId(),
                    savedAccount.getUsername(),
                    savedGuest.getFirstName(),
                    savedGuest.getLastName(),
                    savedAccount.getRole().name()
            );

        } catch (DataIntegrityViolationException ex) {

            // Tranzactia este anulata integral daca apare
            // o eroare de integritate in baza de date.
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Contul nu a putut fi creat. Verificati datele introduse.",
                    ex
            );
        }
    }

    // Eliminam spatiile inutile din datele introduse.
    private String normalize(String value) {

        return value == null ? "" : value.strip();
    }
}