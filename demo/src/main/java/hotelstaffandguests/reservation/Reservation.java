package hotelstaffandguests.reservation;

import hotelstaffandguests.hotel.Hotel;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.guest.Guest;

import jakarta.persistence.*;

import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reservations")
@Check(constraints = "check_out > check_in AND guest_count > 0")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hotelul in care se face rezervarea.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hotel_id", nullable = false)
    private Hotel hotel;

    // Camera rezervata.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // Oaspetele titular.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "primary_guest_id", nullable = false)
    private Guest primaryGuest;

    // Perioada rezervarii.
    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    // Numarul total de oaspeti, inclusiv copiii.
    @Column(name = "guest_count", nullable = false)
    private Integer guestCount;

    // Tariful total pe noapte.
    @Column(
            name = "nightly_rate",
            nullable = false,
            precision = 10,
            scale = 2
    )
    private BigDecimal nightlyRate;

    // Costul total al cazarii.
    @Column(
            name = "total_amount",
            nullable = false,
            precision = 12,
            scale = 2
    )
    private BigDecimal totalAmount;

    // ==============================
    // SISTEMUL DE TARIFARE DINAMICA
    // ==============================

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "pricing_policy",
            nullable = false,
            length = 20
    )
    private PricingPolicy pricingPolicy = PricingPolicy.LEGACY;

    // Numarul adultilor.
    @Column(name = "adult_count")
    private Integer adultCount;

    // Varstele copiilor, salvate in format JSON.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(
            name = "child_ages",
            columnDefinition = "JSON"
    )
    private List<Integer> childAges;

    // Tariful de baza la momentul rezervarii.
    @Column(
            name = "base_rate_snapshot",
            precision = 10,
            scale = 2
    )
    private BigDecimal baseRateSnapshot;

    // Costul total pentru adulti.
    @Column(
            name = "adults_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal adultsAmount;

    // Costul total pentru copii.
    @Column(
            name = "children_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal childrenAmount;

    // Reducerea acordata pentru sejururile lungi.
    @Column(
            name = "long_stay_discount_amount",
            precision = 12,
            scale = 2
    )
    private BigDecimal longStayDiscountAmount;

    // ==============================
    // STATUSUL REZERVARII
    // ==============================

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(
            name = "status",
            nullable = false,
            length = 20
    )
    private Status status = Status.CONFIRMED;

    @Column(
            name = "checked_in_at",
            columnDefinition = "TIMESTAMP"
    )
    private Instant checkedInAt;

    @Column(
            name = "checked_out_at",
            columnDefinition = "TIMESTAMP"
    )
    private Instant checkedOutAt;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP"
    )
    private Instant createdAt;

    // Protectie impotriva modificarilor concurente.
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public enum Status {

        CONFIRMED,

        CHECKED_IN,

        CHECKED_OUT,

        CANCELLED
    }

    // Versiunile sistemului de tarifare.
    public enum PricingPolicy {

        LEGACY,

        DYNAMIC_V1
    }

    public Reservation() {
    }

    @PrePersist
    public void beforeInsert() {

        if (createdAt == null) {

            createdAt = Instant.now();
        }
    }

    // ==============================
    // GETTERE SI SETTERE EXISTENTE
    // ==============================

    public Long getId() {
        return id;
    }

    public Hotel getHotel() {
        return hotel;
    }

    public void setHotel(Hotel hotel) {
        this.hotel = hotel;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public Guest getPrimaryGuest() {
        return primaryGuest;
    }

    public void setPrimaryGuest(Guest primaryGuest) {
        this.primaryGuest = primaryGuest;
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

    public Integer getGuestCount() {
        return guestCount;
    }

    public void setGuestCount(Integer guestCount) {
        this.guestCount = guestCount;
    }

    public BigDecimal getNightlyRate() {
        return nightlyRate;
    }

    public void setNightlyRate(BigDecimal nightlyRate) {
        this.nightlyRate = nightlyRate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(Instant checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public Instant getCheckedOutAt() {
        return checkedOutAt;
    }

    public void setCheckedOutAt(Instant checkedOutAt) {
        this.checkedOutAt = checkedOutAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getVersion() {
        return version;
    }

    // ==============================
    // GETTERE SI SETTERE NOI
    // ==============================

    public PricingPolicy getPricingPolicy() {
        return pricingPolicy;
    }

    public void setPricingPolicy(
            PricingPolicy pricingPolicy
    ) {

        this.pricingPolicy = pricingPolicy;
    }

    public Integer getAdultCount() {
        return adultCount;
    }

    public void setAdultCount(Integer adultCount) {
        this.adultCount = adultCount;
    }

    public List<Integer> getChildAges() {

        return childAges == null
                ? null
                : List.copyOf(childAges);
    }

    public void setChildAges(List<Integer> childAges) {

        this.childAges = childAges == null
                ? null
                : new ArrayList<>(childAges);
    }

    public BigDecimal getBaseRateSnapshot() {
        return baseRateSnapshot;
    }

    public void setBaseRateSnapshot(
            BigDecimal baseRateSnapshot
    ) {

        this.baseRateSnapshot = baseRateSnapshot;
    }

    public BigDecimal getAdultsAmount() {
        return adultsAmount;
    }

    public void setAdultsAmount(
            BigDecimal adultsAmount
    ) {

        this.adultsAmount = adultsAmount;
    }

    public BigDecimal getChildrenAmount() {
        return childrenAmount;
    }

    public void setChildrenAmount(
            BigDecimal childrenAmount
    ) {

        this.childrenAmount = childrenAmount;
    }

    public BigDecimal getLongStayDiscountAmount() {
        return longStayDiscountAmount;
    }

    public void setLongStayDiscountAmount(
            BigDecimal longStayDiscountAmount
    ) {

        this.longStayDiscountAmount =
                longStayDiscountAmount;
    }

    // ==============================
    // METODE AUXILIARE
    // ==============================

    public boolean hasDynamicPricing() {

        return pricingPolicy == PricingPolicy.DYNAMIC_V1;
    }

    public Integer getChildCount() {

        return childAges == null
                ? null
                : childAges.size();
    }
}