package hotelstaffandguests.security;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthMeController {

    private final UserAccountRepository userAccountRepository;

    public AuthMeController(
            UserAccountRepository userAccountRepository
    ) {
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public Map<String, Object> me(Authentication authentication) {

        // Verificam daca utilizatorul este autentificat.
        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        // Identificam contul utilizatorului autentificat.
        UserAccount account = userAccountRepository
                .findByUsername(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Sesiune invalida."
                ));

        // Verificam daca titularul si contul sunt active.
        if (!account.canAuthenticate()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Cont inactiv sau asociere invalida."
            );
        }

        // Verificam daca rolul din sesiune este inca valid.
        boolean validRole = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals(
                                "ROLE_" + account.getRole().name()
                        )
                );

        if (!validRole) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Rolul contului a fost modificat. Autentificati-va din nou."
            );
        }

        // Construim raspunsul pentru toate tipurile de conturi.
        Map<String, Object> result = new LinkedHashMap<>();

        result.put("username", account.getUsername());
        result.put("role", account.getRole().name());

        if (account.isGuestAccount()) {

            // Cont de client.
            result.put("employeeId", null);
            result.put("guestId", account.getGuest().getId());
            result.put("firstName", account.getGuest().getFirstName());
            result.put("lastName", account.getGuest().getLastName());

        } else {

            // Cont de angajat.
            result.put("employeeId", account.getEmployee().getId());
            result.put("guestId", null);
            result.put("firstName", account.getEmployee().getFirstName());
            result.put("lastName", account.getEmployee().getLastName());
        }

        return result;
    }
}