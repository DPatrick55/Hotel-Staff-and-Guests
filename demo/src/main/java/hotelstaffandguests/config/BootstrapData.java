
package hotelstaffandguests.config;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.employee.EmployeeRepository;
import hotelstaffandguests.hotel.Hotel;
import hotelstaffandguests.hotel.HotelRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(
        name = "bootstrap.enabled",
        havingValue = "true"
)
public class BootstrapData implements ApplicationRunner {

    private final HotelRepository hotelRepository;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;

    @Value("${BOOTSTRAP_HOTEL_NAME}")
    private String hotelName;

    @Value("${BOOTSTRAP_HOTEL_ADDRESS}")
    private String hotelAddress;

    @Value("${BOOTSTRAP_HOTEL_PHONE}")
    private String hotelPhone;

    @Value("${BOOTSTRAP_ADMIN_FIRST_NAME}")
    private String adminFirstName;

    @Value("${BOOTSTRAP_ADMIN_LAST_NAME}")
    private String adminLastName;

    @Value("${BOOTSTRAP_ADMIN_EMAIL}")
    private String adminEmail;

    @Value("${BOOTSTRAP_ADMIN_PHONE}")
    private String adminPhone;

    @Value("${BOOTSTRAP_ADMIN_USERNAME}")
    private String adminUsername;

    @Value("${BOOTSTRAP_ADMIN_PASSWORD}")
    private String adminPassword;

    public BootstrapData(
            HotelRepository hotelRepository,
            EmployeeRepository employeeRepository,
            UserAccountRepository userAccountRepository
    ) {
        this.hotelRepository = hotelRepository;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        // Nu cream din nou contul la fiecare pornire.
        if (userAccountRepository.findByUsername(adminUsername).isPresent()) {
            return;
        }

        // Evitam initializarea peste date existente,
        // daca nu avem deja contul de bootstrap.
        if (hotelRepository.count() > 0
                || employeeRepository.count() > 0
                || userAccountRepository.count() > 0) {

            throw new IllegalStateException(
                    "Bootstrap-ul nu poate fi executat peste date existente."
            );
        }

        validateRequiredValues();

        // 1. Cream hotelul.
        Hotel hotel = new Hotel();
        hotel.setName(hotelName);
        hotel.setAddress(hotelAddress);
        hotel.setPhone(hotelPhone);
        hotel.setTimezone("Europe/Bucharest");

        hotel = hotelRepository.save(hotel);

        // 2. Cream angajatul administrator.
        Employee employee = new Employee();
        employee.setHotel(hotel);
        employee.setFirstName(adminFirstName);
        employee.setLastName(adminLastName);
        employee.setEmail(adminEmail);
        employee.setPhone(adminPhone);
        employee.setDepartment(Employee.Department.MANAGEMENT);
        employee.setActive(true);

        employee = employeeRepository.save(employee);

        // 3. Cream contul ADMIN.
        UserAccount admin = new UserAccount();
        admin.setEmployee(employee);
        admin.setUsername(adminUsername);
        admin.setPassword(adminPassword);
        admin.setRole(UserAccount.Role.ADMIN);
        admin.setActive(true);

        userAccountRepository.save(admin);
    }

    private void validateRequiredValues() {
        requireText(hotelName, "BOOTSTRAP_HOTEL_NAME");
        requireText(hotelAddress, "BOOTSTRAP_HOTEL_ADDRESS");
        requireText(hotelPhone, "BOOTSTRAP_HOTEL_PHONE");
        requireText(adminFirstName, "BOOTSTRAP_ADMIN_FIRST_NAME");
        requireText(adminLastName, "BOOTSTRAP_ADMIN_LAST_NAME");
        requireText(adminEmail, "BOOTSTRAP_ADMIN_EMAIL");
        requireText(adminPhone, "BOOTSTRAP_ADMIN_PHONE");
        requireText(adminUsername, "BOOTSTRAP_ADMIN_USERNAME");
        requireText(adminPassword, "BOOTSTRAP_ADMIN_PASSWORD");
    }

    private void requireText(String value, String variableName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Lipseste variabila obligatorie: " + variableName
            );
        }
    }
}
