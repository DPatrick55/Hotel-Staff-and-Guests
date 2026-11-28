
package hotelstaffandguests.notification;

import hotelstaffandguests.account.UserAccount;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    @PersistenceContext
    private EntityManager entityManager;

    public NotificationService(
            NotificationRepository notificationRepository,
            ApplicationEventPublisher eventPublisher) {

        this.notificationRepository = notificationRepository;
        this.eventPublisher = eventPublisher;
    }

    // Eveniment intern pentru o notificare noua.
    public record NotificationCreatedEvent(
            Long notificationId,
            Long recipientId,
            String type,
            String entityType,
            Long entityId
    ) {
    }

    // Identificam utilizatorul autentificat.
    private UserAccount getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie."
            );
        }

        List<UserAccount> accounts =
                entityManager.createQuery(
                                "SELECT a FROM UserAccount a " +
                                        "WHERE a.username = :username " +
                                        "AND a.active = true",
                                UserAccount.class
                        )
                        .setParameter(
                                "username",
                                authentication.getName()
                        )
                        .getResultList();

        if (accounts.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Utilizatorul nu exista sau este inactiv."
            );
        }

        return accounts.get(0);
    }

    // Returnam ID-ul contului autentificat.
    @Transactional(readOnly = true)
    public Long getCurrentUserId() {

        UserAccount currentUser = getCurrentUser();

        return currentUser.getId();
    }

    // GET - Citim notificarile utilizatorului.
    // Suportam si recuperarea prin afterId.
    @Transactional(readOnly = true)
    public Map<String, Object> getNotifications(
            boolean unread,
            Long afterId,
            int page,
            int size) {

        // 1. Validam parametrii de paginare.
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametrii de paginare sunt invalizi."
            );
        }

        // 2. Validam afterId.
        if (afterId != null && afterId < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "afterId trebuie sa fie pozitiv sau zero."
            );
        }

        // 3. Identificam utilizatorul autentificat.
        UserAccount currentUser = getCurrentUser();

        Page<Notification> notifications;

        PageRequest pageable = PageRequest.of(page, size);

        // 4. Recuperam notificarile dupa ultimul ID primit.
        if (afterId != null) {

            if (unread) {

                notifications = notificationRepository
                        .findByRecipient_IdAndIdGreaterThanAndReadAtIsNullOrderByIdAsc(
                                currentUser.getId(),
                                afterId,
                                pageable
                        );

            } else {

                notifications = notificationRepository
                        .findByRecipient_IdAndIdGreaterThanOrderByIdAsc(
                                currentUser.getId(),
                                afterId,
                                pageable
                        );
            }

        } else if (unread) {

            // 5. Returnam doar notificarile necitite.
            notifications = notificationRepository
                    .findByRecipient_IdAndReadAtIsNullOrderByIdDesc(
                            currentUser.getId(),
                            pageable
                    );

        } else {

            // 6. Returnam toate notificarile utilizatorului.
            notifications = notificationRepository
                    .findByRecipient_IdOrderByIdDesc(
                            currentUser.getId(),
                            pageable
                    );
        }

        // 7. Construim lista de notificari.
        List<Map<String, Object>> items =
                new ArrayList<>();

        for (Notification notification :
                notifications.getContent()) {

            Map<String, Object> item =
                    new LinkedHashMap<>();

            item.put("id", notification.getId());
            item.put("type", notification.getType());
            item.put("entityType",
                    notification.getEntityType());
            item.put("entityId",
                    notification.getEntityId());
            item.put("payloadJson",
                    notification.getPayloadJson());
            item.put("createdAt",
                    notification.getCreatedAt());
            item.put("readAt",
                    notification.getReadAt());

            items.add(item);
        }

        // 8. Construim raspunsul paginat.
        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("items", items);
        response.put("page", page);
        response.put("size", size);
        response.put("total",
                notifications.getTotalElements());

        return response;
    }

    // PATCH - Marcam notificarea ca citita.
    @Transactional
    public void markAsRead(Long notificationId) {

        UserAccount currentUser = getCurrentUser();

        Notification notification =
                notificationRepository
                        .findByIdAndRecipient_Id(
                                notificationId,
                                currentUser.getId()
                        )
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Notificarea nu exista."
                                )
                        );

        // Nu modificam din nou o notificare citita.
        if (notification.getReadAt() == null) {

            notification.setReadAt(Instant.now());

            notificationRepository.save(notification);
        }
    }

    // Cream o notificare si publicam evenimentul intern.
    @Transactional
    public Notification createNotification(
            UserAccount recipient,
            String type,
            String entityType,
            Long entityId,
            String payloadJson) {

        // 1. Verificam destinatarul.
        if (recipient == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Destinatarul notificarii este obligatoriu."
            );
        }

        // 2. Construim notificarea.
        Notification notification = new Notification();

        notification.setRecipient(recipient);
        notification.setType(type);
        notification.setEntityType(entityType);
        notification.setEntityId(entityId);
        notification.setPayloadJson(payloadJson);

        // 3. Salvam notificarea in MySQL.
        Notification savedNotification =
                notificationRepository.saveAndFlush(notification);

        // 4. Publicam evenimentul intern Spring.
        eventPublisher.publishEvent(
                new NotificationCreatedEvent(
                        savedNotification.getId(),
                        recipient.getId(),
                        savedNotification.getType(),
                        savedNotification.getEntityType(),
                        savedNotification.getEntityId()
                )
        );

        return savedNotification;
    }
}
