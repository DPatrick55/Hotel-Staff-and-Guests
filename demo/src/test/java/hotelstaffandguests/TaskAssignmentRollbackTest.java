package hotelstaffandguests;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.task.Task;
import hotelstaffandguests.task.TaskAssignmentService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "bootstrap.enabled=false")
class TaskAssignmentRollbackTest {

    @Autowired
    private TaskAssignmentService taskAssignmentService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void testRollbackTaskAssignmentAndNotifications() {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        // 1. Cream o sarcina temporara, independenta
        // de sarcinile existente in aplicatie.
        Long taskId = transactionTemplate.execute(status -> {

            Task task = new Task();

            task.setRoom(
                    entityManager.getReference(Room.class, 1L)
            );

            task.setAssignedTo(
                    entityManager.getReference(Employee.class, 7L)
            );

            task.setCreatedBy(
                    entityManager.getReference(UserAccount.class, 1L)
            );

            task.setTitle("TEST AUTOMAT ROLLBACK");
            task.setDescription("Sarcina temporara pentru testarea rollback.");

            task.setType(Task.TaskType.CLEANING);
            task.setDepartment(Employee.Department.HOUSEKEEPING);
            task.setPriority(Task.Priority.NORMAL);
            task.setStatus(Task.Status.OPEN);

            task.setDueAt(
                    Instant.now().plusSeconds(3600)
            );

            entityManager.persist(task);
            entityManager.flush();

            return task.getId();
        });

        assertNotNull(taskId);

        try {

            // 2. Citim dinamic starea initiala.
            Long assignedBefore = jdbcTemplate.queryForObject(
                    "SELECT assigned_to FROM tasks WHERE id = ?",
                    Long.class,
                    taskId
            );

            Long versionBefore = jdbcTemplate.queryForObject(
                    "SELECT version FROM tasks WHERE id = ?",
                    Long.class,
                    taskId
            );

            Long notificationsBefore = countNotifications(taskId);

            assertEquals(Long.valueOf(7), assignedBefore);
            assertNotNull(versionBefore);
            assertEquals(Long.valueOf(0), notificationsBefore);

            // 3. Realocam sarcina intr-o tranzactie controlata.
            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> transactionTemplate.executeWithoutResult(status -> {

                        Task task = taskAssignmentService.assign(
                                taskId,
                                6L,
                                versionBefore
                        );

                        // Verificam responsabilul nou.
                        assertEquals(
                                Long.valueOf(6),
                                task.getAssignedTo().getId()
                        );

                        // Verificam incrementarea versiunii.
                        assertEquals(
                                versionBefore.longValue() + 1,
                                task.getVersion().longValue()
                        );

                        entityManager.flush();

                        // Verificam cele doua notificari:
                        // responsabilul vechi si responsabilul nou.
                        Long notificationsDuring =
                                countNotifications(taskId);

                        assertEquals(
                                notificationsBefore.longValue() + 2,
                                notificationsDuring.longValue()
                        );

                        // 4. Simulam o eroare pentru a declansa rollback.
                        throw new IllegalStateException("ROLLBACK_TEST");
                    })
            );

            assertEquals(
                    "ROLLBACK_TEST",
                    exception.getMessage()
            );

            // 5. Citim starea dupa rollback.
            Long assignedAfter = jdbcTemplate.queryForObject(
                    "SELECT assigned_to FROM tasks WHERE id = ?",
                    Long.class,
                    taskId
            );

            Long versionAfter = jdbcTemplate.queryForObject(
                    "SELECT version FROM tasks WHERE id = ?",
                    Long.class,
                    taskId
            );

            Long notificationsAfter = countNotifications(taskId);

            String statusAfter = jdbcTemplate.queryForObject(
                    "SELECT status FROM tasks WHERE id = ?",
                    String.class,
                    taskId
            );

            // 6. Confirmam anularea tuturor modificarilor.
            assertEquals(assignedBefore, assignedAfter);
            assertEquals(versionBefore, versionAfter);
            assertEquals(notificationsBefore, notificationsAfter);
            assertEquals("OPEN", statusAfter);

        } finally {

            // 7. Eliminam datele temporare chiar daca testul esueaza.
            transactionTemplate.executeWithoutResult(status -> {

                jdbcTemplate.update(
                        "DELETE FROM notifications " +
                                "WHERE entity_type = 'TASK' " +
                                "AND entity_id = ?",
                        taskId
                );

                jdbcTemplate.update(
                        "DELETE FROM tasks WHERE id = ?",
                        taskId
                );
            });
        }
    }

    private Long countNotifications(Long taskId) {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications " +
                        "WHERE entity_type = 'TASK' " +
                        "AND entity_id = ?",
                Long.class,
                taskId
        );
    }
}