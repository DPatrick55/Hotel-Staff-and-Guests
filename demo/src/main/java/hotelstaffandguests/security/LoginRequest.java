
package hotelstaffandguests.security;

public record LoginRequest(
        String username,
        String password
) {
}
