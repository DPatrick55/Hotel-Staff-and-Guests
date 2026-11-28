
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
public class TaskStatusController {

    private final TaskStatusService taskStatusService;

    public TaskStatusController(
            TaskStatusService taskStatusService) {

        this.taskStatusService = taskStatusService;
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTIONIST', 'STAFF')")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable Long id,
            @RequestBody StatusUpdateRequest request) {

        // 1. Validam datele primite.
        if (request.getStatus() == null
                || request.getExpectedVersion() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Statusul si versiunea sunt obligatorii."
            );
        }

        // 2. Actualizam sarcina.
        Task task = taskStatusService.updateStatus(
                id,
                request.getStatus(),
                request.getExpectedVersion()
        );

        // 3. Construim raspunsul.
        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("id", task.getId());
        response.put("status", task.getStatus().name());
        response.put("version", task.getVersion());
        response.put("completedAt", task.getCompletedAt());

        return ResponseEntity.ok(response);
    }

    // Datele primite de la client.
    public static class StatusUpdateRequest {

        private Task.Status status;
        private Long expectedVersion;

        public StatusUpdateRequest() {
        }

        public Task.Status getStatus() {
            return status;
        }

        public void setStatus(Task.Status status) {
            this.status = status;
        }

        public Long getExpectedVersion() {
            return expectedVersion;
        }

        public void setExpectedVersion(Long expectedVersion) {
            this.expectedVersion = expectedVersion;
        }
    }
}
