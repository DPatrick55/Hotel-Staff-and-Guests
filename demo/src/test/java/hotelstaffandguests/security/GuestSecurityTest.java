package hotelstaffandguests.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "bootstrap.enabled=false"
)
class GuestSecurityTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private HttpClient client;

    private String username;
    private String email;

    private static final String PASSWORD =
            "GuestSecurity2026!";

    // Initializam un client HTTP separat pentru fiecare test.
    @BeforeEach
    void setUp() {

        String uniqueId = UUID.randomUUID().toString();

        username = "guest.security." + uniqueId;
        email = username + "@example.com";

        CookieManager cookieManager = new CookieManager();

        cookieManager.setCookiePolicy(
                CookiePolicy.ACCEPT_ALL
        );

        client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    // Stergem exclusiv datele generate de testul curent.
    @AfterEach
    void cleanUp() {

        jdbcTemplate.update(
                """
                DELETE FROM user_accounts
                WHERE username = ?
                AND role = 'GUEST'
                """,
                username
        );

        jdbcTemplate.update(
                """
                DELETE FROM guests
                WHERE email = ?
                """,
                email
        );
    }

    // Construim URL-ul serverului de test.
    private String url(String path) {

        return "http://localhost:" + port + path;
    }

    // Executam o cerere HTTP GET.
    private HttpResponse<String> get(String path)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url(path)))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Obtinem tokenul CSRF si pastram cookie-ul sesiunii.
    private String getCsrfToken() throws Exception {

        HttpResponse<String> response =
                get("/api/v1/auth/csrf");

        assertEquals(200, response.statusCode());

        JsonNode json =
                jsonMapper.readTree(response.body());

        String token = json.get("token").asText();

        assertNotNull(token);
        assertFalse(token.isBlank());

        return token;
    }

    // Executam o cerere POST cu sau fara token CSRF.
    private HttpResponse<String> post(
            String path,
            Object body,
            boolean includeCsrf
    ) throws Exception {

        HttpRequest.Builder builder =
                HttpRequest.newBuilder()
                        .uri(URI.create(url(path)))
                        .timeout(Duration.ofSeconds(20))
                        .header(
                                "Content-Type",
                                "application/json"
                        )
                        .header(
                                "Accept",
                                "application/json"
                        );

        if (includeCsrf) {

            builder.header(
                    "X-CSRF-TOKEN",
                    getCsrfToken()
            );
        }

        String json = jsonMapper.writeValueAsString(body);

        HttpRequest request = builder
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Construim datele clientului de test.
    private Map<String, String> registrationBody() {

        return Map.of(
                "firstName", "Andrei",
                "lastName", "SecurityTest",
                "email", email,
                "phone", "0755123456",
                "username", username,
                "password", PASSWORD
        );
    }

    // Inregistram un client prin endpointul public.
    private HttpResponse<String> register()
            throws Exception {

        return post(
                "/api/v1/auth/register",
                registrationBody(),
                true
        );
    }

    // Inregistram si autentificam clientul.
    private void registerAndLogin() throws Exception {

        HttpResponse<String> registration = register();

        assertEquals(
                201,
                registration.statusCode(),
                registration.body()
        );

        HttpResponse<String> login = post(
                "/api/v1/auth/login",
                Map.of(
                        "username", username,
                        "password", PASSWORD
                ),
                true
        );

        assertEquals(
                200,
                login.statusCode(),
                login.body()
        );

        // Confirmam identitatea si rolul sesiunii.
        HttpResponse<String> me =
                get("/api/v1/auth/me");

        assertEquals(200, me.statusCode());

        JsonNode json =
                jsonMapper.readTree(me.body());

        assertEquals(
                username,
                json.get("username").asText()
        );

        assertEquals(
                "GUEST",
                json.get("role").asText()
        );
    }

    // TEST 1 - Inregistrarea publica a clientului.
    @Test
    void shouldAllowPublicGuestRegistration()
            throws Exception {

        HttpResponse<String> response = register();

        assertEquals(
                201,
                response.statusCode(),
                response.body()
        );

        JsonNode json =
                jsonMapper.readTree(response.body());

        assertEquals(
                username,
                json.get("username").asText()
        );

        assertEquals(
                "GUEST",
                json.get("role").asText()
        );

        assertTrue(
                json.get("accountId").asLong() > 0
        );

        assertTrue(
                json.get("guestId").asLong() > 0
        );

        assertFalse(json.has("password"));
    }

    // TEST 2 - Autentificarea si identificarea clientului.
    @Test
    void shouldAuthenticateGuestAndReturnProfile()
            throws Exception {

        registerAndLogin();

        HttpResponse<String> response =
                get("/api/v1/auth/me");

        assertEquals(200, response.statusCode());

        JsonNode json =
                jsonMapper.readTree(response.body());

        assertEquals(
                username,
                json.get("username").asText()
        );

        assertEquals(
                "GUEST",
                json.get("role").asText()
        );

        assertTrue(json.get("employeeId").isNull());

        assertTrue(
                json.get("guestId").asLong() > 0
        );

        assertEquals(
                "Andrei",
                json.get("firstName").asText()
        );

        assertEquals(
                "SecurityTest",
                json.get("lastName").asText()
        );

        assertFalse(json.has("password"));
    }

    // TEST 3 - Respingerea parolei gresite.
    @Test
    void shouldRejectInvalidPassword()
            throws Exception {

        assertEquals(201, register().statusCode());

        HttpResponse<String> response = post(
                "/api/v1/auth/login",
                Map.of(
                        "username", username,
                        "password", "ParolaGresita!"
                ),
                true
        );

        assertEquals(401, response.statusCode());

        assertEquals(
                401,
                get("/api/v1/auth/me").statusCode()
        );
    }

    // TEST 4 - Blocarea inregistrarii fara CSRF.
    @Test
    void shouldRejectRegistrationWithoutCsrf()
            throws Exception {

        HttpResponse<String> response = post(
                "/api/v1/auth/register",
                registrationBody(),
                false
        );

        assertEquals(403, response.statusCode());

        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM user_accounts
                WHERE username = ?
                """,
                Long.class,
                username
        );

        assertEquals(0L, count.longValue());
    }

    // TEST 5 - Prevenirea username-urilor duplicate.
    @Test
    void shouldRejectDuplicateRegistration()
            throws Exception {

        assertEquals(201, register().statusCode());

        HttpResponse<String> response = register();

        assertEquals(409, response.statusCode());

        Long accountCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM user_accounts
                WHERE username = ?
                """,
                Long.class,
                username
        );

        Long guestCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM guests
                WHERE email = ?
                """,
                Long.class,
                email
        );

        assertEquals(1L, accountCount.longValue());
        assertEquals(1L, guestCount.longValue());
    }

    // TEST 6 - Blocarea accesului fara autentificare.
    @Test
    void shouldRejectUnauthenticatedProfileAccess()
            throws Exception {

        HttpResponse<String> response =
                get("/api/v1/auth/me");

        assertEquals(401, response.statusCode());
    }

    // TEST 7 - Blocarea endpointurilor interne.
    @Test
    void shouldBlockGuestFromInternalEndpoints()
            throws Exception {

        registerAndLogin();

        String[] protectedEndpoints = {
                "/api/v1/accounts",
                "/api/v1/reservations",
                "/api/v1/tasks",
                "/api/v1/notifications",
                "/api/v1/guests",
                "/api/v1/employees",
                "/api/v1/rooms",
                "/api/v1/room-types"
        };

        for (String endpoint : protectedEndpoints) {

            HttpResponse<String> response =
                    get(endpoint);

            assertEquals(
                    403,
                    response.statusCode(),
                    "Acces nepermis la: " + endpoint
            );
        }
    }

    // TEST 8 - Blocarea accesului la Gemini administrativ.
    @Test
    void shouldBlockGuestFromAdministrativeGemini()
            throws Exception {

        registerAndLogin();

        HttpResponse<String> response = post(
                "/api/v1/ai/suggestions",
                Map.of(
                        "roomId", 1,
                        "inputText",
                        "Aerul conditionat nu functioneaza."
                ),
                true
        );

        assertEquals(403, response.statusCode());
    }

    // TEST 9 - Logout si invalidarea sesiunii.
    @Test
    void shouldLogoutGuestAndInvalidateSession()
            throws Exception {

        registerAndLogin();

        HttpResponse<String> logout = post(
                "/api/v1/auth/logout",
                Map.of(),
                true
        );

        assertEquals(204, logout.statusCode());

        HttpResponse<String> me =
                get("/api/v1/auth/me");

        assertEquals(401, me.statusCode());
    }

    // TEST 10 - Blocarea logout-ului fara token CSRF.
    @Test
    void shouldRejectLogoutWithoutCsrf()
            throws Exception {

        registerAndLogin();

        HttpResponse<String> logout = post(
                "/api/v1/auth/logout",
                Map.of(),
                false
        );

        assertEquals(403, logout.statusCode());

        // Sesiunea trebuie sa ramana activa.
        HttpResponse<String> me =
                get("/api/v1/auth/me");

        assertEquals(200, me.statusCode());
    }
}