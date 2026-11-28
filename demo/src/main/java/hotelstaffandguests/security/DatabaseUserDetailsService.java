package hotelstaffandguests.security;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatabaseUserDetailsService
        implements UserDetailsService {

    private final UserAccountRepository userAccountRepository;

    public DatabaseUserDetailsService(
            UserAccountRepository userAccountRepository
    ) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        // Identificam contul utilizatorului.
        UserAccount account = userAccountRepository
                .findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Utilizator sau parola invalida."
                ));

        // Verificam daca rolul contului este valid.
        if (account.getRole() == null) {
            throw new UsernameNotFoundException(
                    "Contul utilizatorului este invalid."
            );
        }

        // Verificam daca titularul si contul sunt active.
        // Functioneaza atat pentru angajati, cat si pentru clienti.
        boolean enabled = account.canAuthenticate();

        // Identificam parola salvata in baza de date.
        String storedPassword = account.getPassword();

        if (storedPassword == null || storedPassword.isBlank()) {
            throw new UsernameNotFoundException(
                    "Contul utilizatorului este invalid."
            );
        }

        // Compatibilitate temporara cu parolele vechi.
        // Conturile noi GUEST trebuie sa utilizeze BCrypt.
        if (!storedPassword.startsWith("{bcrypt}")) {

            if (account.isGuestAccount()) {
                throw new UsernameNotFoundException(
                        "Contul clientului este invalid."
                );
            }

            storedPassword = "{noop}" + storedPassword;
        }

        // Construim utilizatorul pentru Spring Security.
        return User.withUsername(account.getUsername())
                .password(storedPassword)
                .roles(account.getRole().name())
                .disabled(!enabled)
                .build();
    }
}