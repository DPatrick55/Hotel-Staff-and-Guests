
package hotelstaffandguests.guest.dto;

public record GuestUpdateRequest(
        String firstName,
        String lastName,
        String email,
        String phone,
        Boolean active
) {
}
