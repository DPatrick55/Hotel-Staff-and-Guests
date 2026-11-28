
package hotelstaffandguests.employee.dto;

import hotelstaffandguests.employee.Employee;

public record EmployeeUpdateRequest(
        String firstName,
        String lastName,
        String email,
        String phone,
        Employee.Department department,
        Boolean active
) {
}
