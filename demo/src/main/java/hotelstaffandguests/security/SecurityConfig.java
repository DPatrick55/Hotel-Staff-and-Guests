package hotelstaffandguests.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.session.ConcurrentSessionFilter;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SessionRegistry sessionRegistry,
            JsonMapper jsonMapper
    ) throws Exception {

        http

                // Protectie CSRF pentru cererile care modifica date.
                .csrf(csrf -> csrf.csrfTokenRepository(
                        new HttpSessionCsrfTokenRepository()
                ))

                // Folosim sesiuni HTTP.
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.IF_REQUIRED
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // ==============================
                        // AUTENTIFICARE SI ACCES PUBLIC
                        // ==============================

                        // Obtinem tokenul CSRF.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/auth/csrf"
                        ).permitAll()

                        // Autentificarea si inregistrarea clientilor.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/register"
                        ).permitAll()

                        // Pagini accesibile fara autentificare.
                        .requestMatchers(
                                "/error",
                                "/login.html"
                        ).permitAll()

                        // Fisierul CSS comun interfetelor.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/hotel-ui.css"
                        ).permitAll()

                        // Datele utilizatorului autentificat.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/auth/me"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF",
                                "GUEST"
                        )

                        // ==============================
                        // PORTALUL CLIENTILOR - GUEST
                        // ==============================

                        // Portalul dedicat exclusiv clientilor.
                        .requestMatchers(
                                "/guest.html"
                        ).hasRole("GUEST")

                        // ==============================
                        // BIBLIOTECA VUE.JS
                        // ==============================

                        // Biblioteca este folosita de ambele interfete.
                        .requestMatchers(
                                HttpMethod.GET,
                                "/vue.global.prod.js"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF",
                                "GUEST"
                        )

                        // ==============================
                        // INTERFATA PERSONALULUI
                        // ==============================

                        // Clientii nu pot accesa dashboardul
                        // sau aplicatia JavaScript a personalului.
                        .requestMatchers(
                                "/dashboard.html",
                                "/hotel-app.js"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF"
                        )

                                // ==============================
                                // REZERVARI PERSONALE - GUEST
                                // ==============================

                                .requestMatchers(
    HttpMethod.GET,
    "/api/v1/guest/parking"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/parking",
    "/api/v1/guest/parking/*/cancel"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.GET,
    "/api/v1/guest/restaurant"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/restaurant/orders"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.GET,
    "/api/v1/guest/hotel",
    "/api/v1/guest/reviews"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/reviews"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/concierge"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.GET,
    "/api/v1/guest-activity"
).hasAnyRole("ADMIN","RECEPTIONIST")

.requestMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/guest/reservations",
                                        "/api/v1/guest/reservations/*"
                                ).hasRole("GUEST")


.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/reservations",
    "/api/v1/guest/reservations/*/cancel"
).hasRole("GUEST")


.requestMatchers(
    HttpMethod.GET,
    "/api/v1/guest/services"
).hasRole("GUEST")

.requestMatchers(
    HttpMethod.POST,
    "/api/v1/guest/services"
).hasRole("GUEST")

.requestMatchers(
                                        "/api/v1/guest/reservations",
                                        "/api/v1/guest/reservations/**"
                                ).denyAll()

                        // ==============================
                        // REZERVARI
                        // ==============================

                        .requestMatchers(
                                "/api/v1/reservations",
                                "/api/v1/reservations/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        // ==============================
                        // TIPURI DE CAMERE
                        // ==============================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/room-types",
                                "/api/v1/room-types/*"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        .requestMatchers(
                                "/api/v1/room-types",
                                "/api/v1/room-types/**"
                        ).hasRole("ADMIN")

                        // ==============================
                        // ADMINISTRAREA OASPETILOR
                        // ==============================

                        .requestMatchers(
                                "/api/v1/guests",
                                "/api/v1/guests/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        // ==============================
                        // CAMERE
                        // ==============================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/rooms",
                                "/api/v1/rooms/*"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        .requestMatchers(
                                "/api/v1/rooms",
                                "/api/v1/rooms/**"
                        ).hasRole("ADMIN")

                        // ==============================
                        // ANGAJATI
                        // ==============================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/employees",
                                "/api/v1/employees/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        .requestMatchers(
                                "/api/v1/employees",
                                "/api/v1/employees/**"
                        ).hasRole("ADMIN")

                        // ==============================
                        // SARCINI
                        // ==============================

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/tasks",
                                "/api/v1/tasks/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF"
                        )

                        // Personalul poate actualiza statusul.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/tasks/*/status"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF"
                        )

                        .requestMatchers(
                                "/api/v1/tasks",
                                "/api/v1/tasks/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        // ==============================
                        // ADMINISTRAREA CONTURILOR
                        // ==============================

                        .requestMatchers(
                                "/api/v1/accounts",
                                "/api/v1/accounts/**"
                        ).hasRole("ADMIN")

                        // ==============================
                        // ASISTENTUL GEMINI - PERSONAL
                        // ==============================

                        .requestMatchers(
                                "/api/v1/ai",
                                "/api/v1/ai/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST"
                        )

                        // ==============================
                        // ADMINISTRAREA HOTELURILOR
                        // ==============================

                        .requestMatchers(
                                HttpMethod.POST,
                                "/hotels",
                                "/api/v1/hotels"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/hotels/*",
                                "/api/v1/hotels/*"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/hotels/*",
                                "/api/v1/hotels/*"
                        ).hasRole("ADMIN")

                        // ==============================
                        // REGULA GENERALA DE SECURITATE
                        // ==============================

                        // Clientii nu primesc acces automat
                        // la endpointurile personalului.
                        //
                        // Endpointurile dedicate clientilor,
                        // inclusiv Concierge AI si rezervarile
                        // personale, vor fi autorizate explicit
                        // dupa implementarea lor.

                        .anyRequest().hasAnyRole(
                                "ADMIN",
                                "RECEPTIONIST",
                                "STAFF"
                        )
                )

                // ==============================
                // LOGOUT
                // ==============================

                .logout(logout -> logout
                        .logoutUrl("/api/v1/auth/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler(
                                (request, response, authentication) ->
                                        response.setStatus(204)
                        )
                )

                // Autentificarea se realizeaza prin API REST.
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                // ==============================
                // TRATAREA ERORILOR DE SECURITATE
                // ==============================

                .exceptionHandling(ex -> ex

                        .authenticationEntryPoint(
                                (request, response, exception) ->
                                        writeSecurityError(
                                                request,
                                                response,
                                                HttpStatus.UNAUTHORIZED,
                                                "Autentificarea este obligatorie.",
                                                jsonMapper
                                        )
                        )

                        .accessDeniedHandler(
                                (request, response, exception) ->
                                        writeSecurityError(
                                                request,
                                                response,
                                                HttpStatus.FORBIDDEN,
                                                "Nu aveti permisiunea necesara.",
                                                jsonMapper
                                        )
                        )
                );

        // Sesiunile expirate primesc raspuns JSON 401.
        http.addFilterAt(
                new ConcurrentSessionFilter(
                        sessionRegistry,
                        event -> writeSecurityError(
                                event.getRequest(),
                                event.getResponse(),
                                HttpStatus.UNAUTHORIZED,
                                "Sesiunea a expirat.",
                                jsonMapper
                        )
                ),
                ConcurrentSessionFilter.class
        );

        return http.build();
    }

    // Construim raspunsul JSON standardizat.
    private static void writeSecurityError(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String message,
            JsonMapper jsonMapper
    ) throws IOException {

        Map<String, Object> body = new LinkedHashMap<>();

        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", request.getRequestURI());

        response.setStatus(status.value());

        response.setContentType(
                MediaType.APPLICATION_JSON_VALUE
        );

        response.setCharacterEncoding(
                StandardCharsets.UTF_8.name()
        );

        response.setHeader(
                "Cache-Control",
                "no-store"
        );

        response.getWriter().write(
                jsonMapper.writeValueAsString(body)
        );
    }

    // Registrul sesiunilor autentificate.
    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    // Eliminam sesiunile inchise sau expirate.
    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    // Encoder pentru parole.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories
                .createDelegatingPasswordEncoder();
    }
}