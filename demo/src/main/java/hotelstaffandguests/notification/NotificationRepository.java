
package hotelstaffandguests.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // Toate notificarile unui utilizator.
    Page<Notification> findByRecipient_IdOrderByIdDesc(
            Long recipientId,
            Pageable pageable
    );

    // Doar notificarile necitite.
    Page<Notification> findByRecipient_IdAndReadAtIsNullOrderByIdDesc(
            Long recipientId,
            Pageable pageable
    );

    // Cautam notificarea doar daca apartine utilizatorului.
    Optional<Notification> findByIdAndRecipient_Id(
            Long id,
            Long recipientId
    );

    // Recuperam notificarile aparute dupa ultimul ID primit.
    Page<Notification> findByRecipient_IdAndIdGreaterThanOrderByIdAsc(
            Long recipientId,
            Long afterId,
            Pageable pageable
    );

    // Recuperam doar notificarile necitite dupa ultimul ID primit.
    Page<Notification> findByRecipient_IdAndIdGreaterThanAndReadAtIsNullOrderByIdAsc(
            Long recipientId,
            Long afterId,
            Pageable pageable
    );

}
