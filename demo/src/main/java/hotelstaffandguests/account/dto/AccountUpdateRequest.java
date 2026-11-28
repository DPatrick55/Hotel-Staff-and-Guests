
package hotelstaffandguests.account.dto;

import hotelstaffandguests.account.UserAccount;

public record AccountUpdateRequest(
        UserAccount.Role role,
        Boolean active
) {
}
