
package hotelstaffandguests.task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface TaskRepository
        extends JpaRepository<Task, Long> {

    // Verifica sarcinile deschise ale unui angajat.
    boolean existsByAssignedTo_IdAndStatusIn(
            Long employeeId,
            Collection<Task.Status> statuses
    );

    // Returneaza paginat doar sarcinile
    // atribuite unui anumit angajat.
    Page<Task> findByAssignedTo_Id(
            Long employeeId,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.id = :id")
    Optional<Task> findByIdForUpdate(
            @Param("id") Long id
    );

}
