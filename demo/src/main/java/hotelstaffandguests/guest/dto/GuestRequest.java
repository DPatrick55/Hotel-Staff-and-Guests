
package hotelstaffandguests.guest.dto;

public record GuestRequest(
        String firstName,
        String lastName,
        String email,
        String phone
) {
}
