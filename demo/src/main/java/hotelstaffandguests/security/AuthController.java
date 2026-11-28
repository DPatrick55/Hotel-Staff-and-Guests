
package hotelstaffandguests.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.session.SessionRegistry;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {


    private final AuthenticationConfiguration authenticationConfiguration;
    private final SessionRegistry sessionRegistry;

    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthController(
            AuthenticationConfiguration authenticationConfiguration,
            SessionRegistry sessionRegistry
    ) {
        this.authenticationConfiguration = authenticationConfiguration;
        this.sessionRegistry = sessionRegistry;
    }


    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken csrfToken) {
        return csrfToken;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest loginRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) throws Exception {

        if (loginRequest == null
                || loginRequest.username() == null
                || loginRequest.username().isBlank()
                || loginRequest.password() == null
                || loginRequest.password().isBlank()) {

            return ResponseEntity.badRequest().body(
                    Map.of("message", "Username si parola sunt obligatorii.")
            );
        }

        try {
            Authentication authentication =
                    authenticationConfiguration
                            .getAuthenticationManager()
                            .authenticate(
                                    UsernamePasswordAuthenticationToken
                                            .unauthenticated(
                                                    loginRequest.username(),
                                                    loginRequest.password()
                                            )
                            );

            // Cream sau reutilizam sesiunea HTTP.
            request.getSession(true);

            // Schimbam ID-ul sesiunii dupa login.
            request.changeSessionId();

            // Salvam autentificarea in sesiune.
            SecurityContext context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);

            securityContextRepository.saveContext(
                    context, request, response
            );

// Inregistram sesiunea utilizatorului autentificat.
            sessionRegistry.registerNewSession(
                    request.getSession(false).getId(),
                    authentication.getPrincipal()
            );


            return ResponseEntity.ok(
                    Map.of("username", authentication.getName())
            );

        } catch (AuthenticationException exception) {
            return ResponseEntity.status(401).body(
                    Map.of("message", "Username sau parola invalida.")
            );
        }
    }

}
