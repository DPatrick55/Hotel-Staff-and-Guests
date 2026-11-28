
package hotelstaffandguests.account;

import hotelstaffandguests.account.dto.AccountCreateRequest;
import hotelstaffandguests.account.dto.AccountUpdateRequest;
import hotelstaffandguests.account.dto.AccountResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/accounts")
public class UserAccountController {

    private final UserAccountService userAccountService;

    public UserAccountController(
            UserAccountService userAccountService
    ) {
        this.userAccountService = userAccountService;
    }

    // 1. Creeaza un cont de utilizator.
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountResponse> create(
            @RequestBody AccountCreateRequest request
    ) {

        AccountResponse response =
                userAccountService.create(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. Actualizeaza rolul si starea unui cont.
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountResponse> update(
            @PathVariable Long id,
            @RequestBody AccountUpdateRequest request
    ) {

        AccountResponse response =
                userAccountService.update(id, request);

        return ResponseEntity.ok(response);
    }
    // 3. Listeaza toate conturile de utilizator.
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AccountResponse>> findAll() {

        return ResponseEntity.ok(
                userAccountService.findAll()
        );
    }
}
