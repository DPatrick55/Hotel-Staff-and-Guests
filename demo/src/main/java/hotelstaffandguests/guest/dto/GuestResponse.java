
package hotelstaffandguests.guest.dto;

import hotelstaffandguests.guest.Guest;

import java.time.Instant;

public record GuestResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        boolean active,
        Instant createdAt
) {

    public static GuestResponse from(Guest guest) {
        return new GuestResponse(
                guest.getId(),
                guest.getFirstName(),
                guest.getLastName(),
                guest.getEmail(),
                guest.getPhone(),
                guest.isActive(),
                guest.getCreatedAt()
        );
    }
}
