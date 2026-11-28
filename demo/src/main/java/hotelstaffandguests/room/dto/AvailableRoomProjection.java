
package hotelstaffandguests.room.dto;

import java.math.BigDecimal;

public interface AvailableRoomProjection {

    Long getId();

    String getNumber();

    String getRoomTypeName();

    BigDecimal getBaseRate();
}
