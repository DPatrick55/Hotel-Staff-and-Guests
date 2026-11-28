
package hotelstaffandguests.room.dto;

import java.math.BigDecimal;

public record RoomTypeRequest(
        String name,
        Integer capacity,
        BigDecimal baseRate
) {
}
