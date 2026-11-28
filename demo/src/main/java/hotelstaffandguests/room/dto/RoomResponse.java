
package hotelstaffandguests.room.dto;

import hotelstaffandguests.room.Room;

public record RoomResponse(
        Long id,
        Long hotelId,
        Long roomTypeId,
        String number,
        Integer floor,
        String operationalStatus,
        String cleaningStatus,
        Long version
) {

    public static RoomResponse from(Room room) {
        return new RoomResponse(
                room.getId(),
                room.getHotel().getId(),
                room.getRoomType().getId(),
                room.getNumber(),
                room.getFloor(),
                room.getOperationalStatus().name(),
                room.getCleaningStatus().name(),
                room.getVersion()
        );
    }
}
