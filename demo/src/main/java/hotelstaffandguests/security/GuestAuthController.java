package hotelstaffandguests.security;

import hotelstaffandguests.account.GuestAccountService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class GuestAuthController {

    private final GuestAccountService guestAccountService;

    public GuestAuthController(
            GuestAccountService guestAccountService
    ) {
        this.guestAccountService = guestAccountService;
    }

    // Datele primite de la formularul de inregistrare.
    public record GuestRegisterRequest(
            String firstName,
            String lastName,
            String email,
            String phone,
            String username,
            String password
    ) {
    }

    // Endpoint REST pentru inregistrarea clientilor.
    @PostMapping("/register")
    public ResponseEntity<GuestAccountService.RegistrationResponse> register(
            @RequestBody GuestRegisterRequest request
    ) {

        // Verificam daca cererea contine date.
        if (request == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele de inregistrare sunt obligatorii."
            );
        }

        // Apelam serviciul responsabil de crearea contului.
        GuestAccountService.RegistrationResponse result =
                guestAccountService.register(
                        request.firstName(),
                        request.lastName(),
                        request.email(),
                        request.phone(),
                        request.username(),
                        request.password()
                );

        // Returnam HTTP 201 Created.
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(result);
    }
}