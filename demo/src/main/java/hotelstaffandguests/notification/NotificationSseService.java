
package hotelstaffandguests.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionDestroyedEvent;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NotificationSseService {

    private final NotificationRepository notificationRepository;
    private final SessionRegistry sessionRegistry;

    // Fiecare conexiune apartine unui cont si unei sesiuni.
    private record Connection(
            Long recipientId,
            String sessionId
    ) {
    }

    //ConcurrentHashMap este o structura de date folosita pentru a permite accesul concurent din mai multe fire de execuție
    private final Map<SseEmitter, Connection> connections =
            new ConcurrentHashMap<>();

    public NotificationSseService(
            NotificationRepository notificationRepository,
            SessionRegistry sessionRegistry) {

        this.notificationRepository = notificationRepository;
        this.sessionRegistry = sessionRegistry;
    }

    // Verificam daca sesiunea este activa.
    private boolean isSessionActive(String sessionId) {

        SessionInformation session =
                sessionRegistry.getSessionInformation(sessionId);

        return session != null && !session.isExpired();
    }

    // Deschidem conexiunea SSE.
    public SseEmitter subscribe(
            Long recipientId,
            Long lastEventId,
            String sessionId) {

        if (!isSessionActive(sessionId)) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Sesiunea este invalida sau expirata."
            );
        }

        SseEmitter emitter = new SseEmitter(300_000L);

        Connection connection =
                new Connection(recipientId, sessionId);

        emitter.onCompletion(
                () -> connections.remove(emitter)
        );

        emitter.onTimeout(
                () -> closeConnection(emitter)
        );

        emitter.onError(
                error -> connections.remove(emitter)
        );

        synchronized (emitter) {

            connections.put(emitter, connection);

            try {

                boolean connected = sendIfActive(
                        emitter,
                        connection,
                        SseEmitter.event()
                                .comment("connected")
                                .reconnectTime(3000)
                );

                if (connected && lastEventId != null) {

                    replayNotifications(
                            emitter,
                            connection,
                            lastEventId
                    );
                }

            } catch (RuntimeException exception) {

                connections.remove(emitter);
                throw exception;
            }
        }

        return emitter;
    }

    // Inchidem si eliminam conexiunea.
    private void closeConnection(SseEmitter emitter) {

        synchronized (emitter) {

            if (connections.remove(emitter) != null) {

                emitter.complete();
            }
        }
    }

    // Transmitem numai daca sesiunea este inca activa.
    private boolean sendIfActive(
            SseEmitter emitter,
            Connection connection,
            SseEmitter.SseEventBuilder event) {

        synchronized (emitter) {

            if (!connections.containsKey(emitter)) {
                return false;
            }

            if (!isSessionActive(connection.sessionId())) {

                closeConnection(emitter);
                return false;
            }

            try {

                emitter.send(event);

                return true;

            } catch (IOException exception) {

                connections.remove(emitter);

                return false;

            } catch (RuntimeException exception) {

                closeConnection(emitter);

                return false;
            }
        }
    }

    // Construim un eveniment SSE.
    private SseEmitter.SseEventBuilder notificationEvent(
            Long notificationId,
            String type,
            String entityType,
            Long entityId) {

        Map<String, Object> data = Map.of(
                "notificationId", notificationId,
                "entityType", entityType,
                "entityId", entityId
        );

        return SseEmitter.event()
                .id(notificationId.toString())
                .name(type)
                .data(data);
    }

    // Recuperam notificarile pierdute la reconectare.
    private void replayNotifications(
            SseEmitter emitter,
            Connection connection,
            Long lastEventId) {

        Long cursor = lastEventId;

        while (true) {

            Page<Notification> notifications =
                    notificationRepository
                            .findByRecipient_IdAndIdGreaterThanOrderByIdAsc(
                                    connection.recipientId(),
                                    cursor,
                                    PageRequest.of(0, 100)
                            );

            for (Notification notification :
                    notifications.getContent()) {

                boolean sent = sendIfActive(
                        emitter,
                        connection,
                        notificationEvent(
                                notification.getId(),
                                notification.getType(),
                                notification.getEntityType(),
                                notification.getEntityId()
                        )
                );

                if (!sent) {
                    return;
                }

                cursor = notification.getId();
            }

            if (!notifications.hasNext()) {
                break;
            }
        }
    }

    // Transmitem notificarea numai dupa COMMIT.
    //Adica nu vrem ca angajatul sa primeasca notificare cu o sarcina abia dupa ce a fost salvata cu succes
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleNotification(
            NotificationService.NotificationCreatedEvent event) {

        connections.forEach((emitter, connection) -> {

            if (connection.recipientId()
                    .equals(event.recipientId())) {

                sendIfActive(
                        emitter,
                        connection,
                        notificationEvent(
                                event.notificationId(),
                                event.type(),
                                event.entityType(),
                                event.entityId()
                        )
                );
            }
        });
    }

    // Inchidem conexiunile sesiunii distruse.
    @EventListener
    public void onSessionDestroyed(
            SessionDestroyedEvent event) {

        String sessionId = event.getId();

        connections.forEach((emitter, connection) -> {

            if (connection.sessionId().equals(sessionId)) {

                closeConnection(emitter);
            }
        });
    }

    // Verificam sesiunile si trimitem heartbeat
    //lamda_expression de forma parametrii si instructiuni
    // Folosim o expresie Lambda pentru a parcurge
    // toate conexiunile SSE si a transmite periodic
    // un heartbeat sesiunilor active
    @Scheduled(fixedRate = 20_000)
    public void sendHeartbeat() {

        connections.forEach((emitter, connection) -> {

            sendIfActive(
                    emitter,
                    connection,
                    SseEmitter.event()
                            .comment("heartbeat")
            );
        });
    }
}
