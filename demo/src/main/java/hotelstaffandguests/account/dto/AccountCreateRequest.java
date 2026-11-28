
package hotelstaffandguests.account.dto;

import hotelstaffandguests.account.UserAccount;

public record AccountCreateRequest(
        Long employeeId,
        String username,
        String password,
        UserAccount.Role role
) {
}
