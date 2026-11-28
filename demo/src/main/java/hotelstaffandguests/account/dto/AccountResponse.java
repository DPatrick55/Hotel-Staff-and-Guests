
package hotelstaffandguests.account.dto;

import hotelstaffandguests.account.UserAccount;

public record AccountResponse(
        Long id,
        Long employeeId,
        String username,
        UserAccount.Role role,
        boolean active
) {

    public static AccountResponse from(UserAccount account) {

        return new AccountResponse(
                account.getId(),
                account.getEmployee().getId(),
                account.getUsername(),
                account.getRole(),
                account.isActive()
        );
    }
}
