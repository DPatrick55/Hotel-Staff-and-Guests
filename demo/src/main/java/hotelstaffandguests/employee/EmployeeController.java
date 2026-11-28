
package hotelstaffandguests.employee;

import hotelstaffandguests.employee.dto.EmployeeResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PathVariable;
import hotelstaffandguests.employee.dto.EmployeeRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import java.util.Map;
import hotelstaffandguests.employee.dto.EmployeeUpdateRequest;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    // GET /api/v1/employees
    // Returneaza lista paginata a angajatilor.
    @GetMapping
    public Map<String, Object> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pagina sau dimensiunea este invalida."
            );
        }

        Page<EmployeeResponse> result = employeeService
                .findAll(
                        PageRequest.of(
                                page,
                                size,
                                Sort.by("id")
                        )
                )
                .map(EmployeeResponse::from);

        return Map.of(
                "items", result.getContent(),
                "page", result.getNumber(),
                "size", result.getSize(),
                "total", result.getTotalElements()
        );
    }

    // GET /api/v1/employees/{id}
    // Returneaza un angajat dupa ID.
    @GetMapping("/{id}")
    public EmployeeResponse findById(@PathVariable Long id) {
        return EmployeeResponse.from(
                employeeService.findById(id)
        );
    }

    // POST /api/v1/employees
    // Creeaza un angajat nou si returneaza 201 Created.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse create(
            @RequestBody EmployeeRequest request
    ) {
        return EmployeeResponse.from(
                employeeService.create(request)
        );
    }

    // PUT /api/v1/employees/{id}
    // Actualizeaza datele unui angajat existent.
    @PutMapping("/{id}")
    public EmployeeResponse update(
            @PathVariable Long id,
            @RequestBody EmployeeUpdateRequest request
    ) {
        return EmployeeResponse.from(
                employeeService.update(id, request)
        );
    }

    // DELETE /api/v1/employees/{id}
    // Sterge un angajat daca nu incalca regulile de integritate.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        employeeService.delete(id);
    }

}
