
package hotelstaffandguests.employee.dto;

import hotelstaffandguests.employee.Employee;

public record EmployeeResponse(
        Long id,
        Long hotelId,
        String firstName,
        String lastName,
        String email,
        String phone,
        Employee.Department department,
        boolean active
) {

    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getHotel().getId(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getDepartment(),
                employee.isActive()
        );
    }
}
