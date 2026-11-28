
package hotelstaffandguests.room.dto;

import hotelstaffandguests.room.Room;

public record RoomRequest(
        Long roomTypeId,
        String number,
        Integer floor,
        Room.OperationalStatus operationalStatus
) {
}
