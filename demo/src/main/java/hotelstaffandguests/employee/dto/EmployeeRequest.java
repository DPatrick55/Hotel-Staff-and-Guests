
package hotelstaffandguests.employee.dto;

import hotelstaffandguests.employee.Employee;

public record EmployeeRequest(
        Long hotelId,
        String firstName,
        String lastName,
        String email,
        String phone,
        Employee.Department department
) {
}
