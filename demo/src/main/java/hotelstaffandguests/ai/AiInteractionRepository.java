package hotelstaffandguests.ai;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AiInteractionRepository
        extends JpaRepository<AiInteraction, Long> {

    // Blocam interactiunea AI pentru a evita
    // utilizarea simultana a aceleiasi sugestii.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AiInteraction a WHERE a.id = :id")
    Optional<AiInteraction> findByIdForUpdate(
            @Param("id") Long id
    );
}