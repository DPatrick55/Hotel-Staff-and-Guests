
package hotelstaffandguests.notification;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationSseService notificationSseService;

    public NotificationController(
            NotificationService notificationService,
            NotificationSseService notificationSseService) {

        this.notificationService = notificationService;
        this.notificationSseService = notificationSseService;
    }

    // 1. Citim notificarile utilizatorului autentificat.

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getNotifications(
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(required = false) Long afterId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Map<String, Object> response =
                notificationService.getNotifications(
                        unread,
                        afterId,
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }


    // 2. Marcam o notificare drept citita.
    @PatchMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAsRead(@PathVariable Long id) {

        notificationService.markAsRead(id);
    }

// Deschidem conexiunea SSE si recuperam notificarile pierdute.

    @GetMapping(
            value = "/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    @PreAuthorize("isAuthenticated()")
    public SseEmitter stream(
            @RequestHeader(
                    value = "Last-Event-ID",
                    required = false
            ) Long lastEventId,
            HttpServletRequest request) {

        if (lastEventId != null && lastEventId < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Last-Event-ID trebuie sa fie pozitiv sau zero."
            );
        }

        HttpSession session = request.getSession(false);

        if (session == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        Long recipientId =
                notificationService.getCurrentUserId();

        return notificationSseService.subscribe(
                recipientId,
                lastEventId,
                session.getId()
        );
    }


}
