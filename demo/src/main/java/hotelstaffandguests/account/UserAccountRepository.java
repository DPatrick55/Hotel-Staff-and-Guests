package hotelstaffandguests.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository
        extends JpaRepository<UserAccount, Long> {

    // Cautam contul dupa username.
    Optional<UserAccount> findByUsername(String username);

    // Cautam contul asociat unui angajat.
    Optional<UserAccount> findByEmployee_Id(Long employeeId);

    // Cautam contul asociat unui client.
    Optional<UserAccount> findByGuest_Id(Long guestId);

    // Verificam daca username-ul este deja utilizat.
    boolean existsByUsername(String username);

    // Verificam daca un client are deja un cont.
    boolean existsByGuest_Id(Long guestId);

    // Returnam doar conturile angajatilor.
    List<UserAccount> findAllByEmployeeIsNotNull();

    // Returnam doar conturile clientilor.
    List<UserAccount> findAllByRole(UserAccount.Role role);

    // Numaram conturile active ale angajatilor activi.
    long countByRoleAndActiveTrueAndEmployee_ActiveTrue(
            UserAccount.Role role
    );

    // Numaram conturile active ale clientilor activi.
    long countByRoleAndActiveTrueAndGuest_ActiveTrue(
            UserAccount.Role role
    );

    // Serializam operatiile administrative asupra conturilor.
    @Query(
            value = "SELECT id FROM user_accounts ORDER BY id FOR UPDATE",
            nativeQuery = true
    )
    List<Long> lockAccountsForUpdate();

}