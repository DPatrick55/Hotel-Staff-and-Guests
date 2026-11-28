
package hotelstaffandguests.room.dto;

import hotelstaffandguests.room.Room;

public record RoomUpdateRequest(
        Long roomTypeId,
        String number,
        Integer floor,
        Room.OperationalStatus operationalStatus,
        Long version
) {
}
