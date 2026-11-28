
package hotelstaffandguests.room.dto;

import hotelstaffandguests.room.RoomType;
import java.math.BigDecimal;

public record RoomTypeResponse(
        Long id,
        Long hotelId,
        String name,
        Integer capacity,
        BigDecimal baseRate
) {

    public static RoomTypeResponse from(RoomType roomType) {
        return new RoomTypeResponse(
                roomType.getId(),
                roomType.getHotel().getId(),
                roomType.getName(),
                roomType.getCapacity(),
                roomType.getBaseRate()
        );
    }
}
