
package hotelstaffandguests.task;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskAssignmentController {

    private final TaskAssignmentService taskAssignmentService;

    public TaskAssignmentController(
            TaskAssignmentService taskAssignmentService) {

        this.taskAssignmentService = taskAssignmentService;
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<Map<String, Object>> assign(
            @PathVariable Long id,
            @RequestBody AssignmentRequest request) {

        // 1. Verificam datele obligatorii.
        if (request.getEmployeeId() == null
                || request.getExpectedVersion() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Angajatul si versiunea sunt obligatorii."
            );
        }

        // 2. Atribuim sarcina.
        Task task = taskAssignmentService.assign(
                id,
                request.getEmployeeId(),
                request.getExpectedVersion()
        );

        // 3. Construim raspunsul.
        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", task.getId());
        response.put("assignedToId", request.getEmployeeId());
        response.put("status", task.getStatus().name());
        response.put("version", task.getVersion());

        return ResponseEntity.ok(response);
    }

    public static class AssignmentRequest {

        private Long employeeId;
        private Long expectedVersion;

        public AssignmentRequest() {
        }

        public Long getEmployeeId() {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId) {
            this.employeeId = employeeId;
        }

        public Long getExpectedVersion() {
            return expectedVersion;
        }

        public void setExpectedVersion(Long expectedVersion) {
            this.expectedVersion = expectedVersion;
        }
    }
}
