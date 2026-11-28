
package hotelstaffandguests.reservation;

import java.time.LocalDate;
import java.util.List;

public class ReservationUpdateRequest {

    private Long roomId;
    private Long primaryGuestId;
    private List<Long> guestIds;

    private LocalDate checkIn;
    private LocalDate checkOut;

    private Long expectedVersion;

    public ReservationUpdateRequest() {
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public Long getPrimaryGuestId() {
        return primaryGuestId;
    }

    public void setPrimaryGuestId(Long primaryGuestId) {
        this.primaryGuestId = primaryGuestId;
    }

    public List<Long> getGuestIds() {
        return guestIds;
    }

    public void setGuestIds(List<Long> guestIds) {
        this.guestIds = guestIds;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public Long getExpectedVersion() {
        return expectedVersion;
    }

    public void setExpectedVersion(Long expectedVersion) {
        this.expectedVersion = expectedVersion;
    }


    // Date pentru tarifarea dinamica.
    private Integer adultCount;

    private java.util.List<Integer> childAges;

    public Integer getAdultCount() {
        return adultCount;
    }

    public void setAdultCount(Integer adultCount) {
        this.adultCount = adultCount;
    }

    public java.util.List<Integer> getChildAges() {
        return childAges;
    }

    public void setChildAges(
            java.util.List<Integer> childAges
    ) {
        this.childAges = childAges;
    }



    // Asocierea individuala a copiilor:
    // ID oaspete -> varsta copilului.
    private java.util.Map<Long, Integer> childGuestAges;

    public java.util.Map<Long, Integer> getChildGuestAges() {
        return childGuestAges;
    }

    public void setChildGuestAges(
            java.util.Map<Long, Integer> childGuestAges
    ) {
        this.childGuestAges = childGuestAges;
    }

}
