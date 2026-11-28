package hotelstaffandguests.room;

import hotelstaffandguests.room.dto.AvailableRoomProjection;
import hotelstaffandguests.reservation.Reservation;
import hotelstaffandguests.reservation.ReservationRepository;
import hotelstaffandguests.reservation.ReservationPricing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/rooms")
public class RoomAvailabilityController {

    private final RoomAvailabilityService roomAvailabilityService;

    private final ReservationRepository reservationRepository;

    private final Long hotelId;

    public RoomAvailabilityController(
            RoomAvailabilityService roomAvailabilityService,
            ReservationRepository reservationRepository,
            @Value("${app.hotel-id:1}") Long hotelId
    ) {

        this.roomAvailabilityService = roomAvailabilityService;
        this.reservationRepository = reservationRepository;
        this.hotelId = hotelId;
    }

    @GetMapping("/availability")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> findAvailableRooms(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate checkIn,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate checkOut,

            @RequestParam int guestCount,

            @RequestParam(required = false)
            Integer adultCount,

            @RequestParam(required = false)
            List<Integer> childAges,

            @RequestParam(required = false)
            Long reservationId
    ) {

        if (guestCount < 1) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul de oaspeti trebuie sa fie pozitiv."
            );
        }

        // Identificam rezervarea existenta, daca editam.
        Reservation existing = null;

        if (reservationId != null) {

            if (reservationId <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "ID-ul rezervarii este invalid."
                );
            }

            existing = reservationRepository
                    .findById(reservationId)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Rezervarea nu a fost gasita."
                            )
                    );

            if (!hotelId.equals(existing.getHotel().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Rezervarea nu a fost gasita."
                );
            }

            if (existing.getStatus()
                    != Reservation.Status.CONFIRMED) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Doar rezervarile confirmate pot fi modificate."
                );
            }
        }

        boolean compositionProvided =
                adultCount != null || childAges != null;

        boolean legacy =
                existing != null
                        && !existing.hasDynamicPricing()
                        && !compositionProvided;

        int adults;

        List<Integer> children;

        if (!compositionProvided) {

            if (existing != null
                    && existing.hasDynamicPricing()) {

                adults = existing.getAdultCount();

                children = existing.getChildAges();

            } else {

                adults = guestCount;

                children = List.of();
            }

        } else {

            if (adultCount == null || adultCount < 1) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Rezervarea necesita cel putin un adult."
                );
            }

            adults = adultCount;

            children = childAges == null
                    ? List.of()
                    : new ArrayList<>(childAges);
        }

        if (adults < 1 || children == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Componenta oaspetilor este invalida."
            );
        }

        for (Integer age : children) {

            if (age == null || age < 0 || age > 17) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Varsta copilului trebuie sa fie intre 0 si 17 ani."
                );
            }
        }

        if ((long) adults + children.size() != guestCount) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul adultilor si copiilor nu corespunde numarului total de oaspeti."
            );
        }

        // Verificam disponibilitatea camerelor.
        List<AvailableRoomProjection> rooms =
                roomAvailabilityService.findAvailableRooms(
                        hotelId,
                        checkIn,
                        checkOut,
                        guestCount
                );

        long nights = ChronoUnit.DAYS.between(
                checkIn,
                checkOut
        );

        List<Map<String, Object>> result =
                new ArrayList<>();

        Long originalRoomId = existing == null
                ? null
                : existing.getRoom().getId();

        // Camerele disponibile, fara camera originala.
        for (AvailableRoomProjection room : rooms) {

            if (room.getId().equals(originalRoomId)) {
                continue;
            }

            result.add(
                    buildQuote(
                            room.getId(),
                            room.getNumber(),
                            room.getRoomTypeName(),
                            room.getBaseRate(),
                            nights,
                            guestCount,
                            adults,
                            children,
                            legacy,
                            false
                    )
            );
        }

        // Verificam separat camera rezervarii editate.
        if (existing != null) {

            Room originalRoom = existing.getRoom();

            boolean active =
                    originalRoom.getOperationalStatus()
                            == Room.OperationalStatus.ACTIVE;

            boolean capacityOk =
                    originalRoom.getRoomType().getCapacity()
                            >= guestCount;

            LocalDate today = LocalDate.now(
                    ZoneId.of("Europe/Bucharest")
            );

            long blocking =
                    reservationRepository
                            .countBlockingReservationsExcludingId(
                                    originalRoomId,
                                    reservationId,
                                    checkIn,
                                    checkOut,
                                    today
                            );

            if (active && capacityOk && blocking == 0) {

                BigDecimal originalRate =
                        existing.hasDynamicPricing()

                                ? existing.getBaseRateSnapshot()

                                : existing.getNightlyRate();

                result.add(
                        0,
                        buildQuote(
                                originalRoom.getId(),
                                originalRoom.getNumber(),
                                originalRoom.getRoomType().getName(),
                                originalRate,
                                nights,
                                guestCount,
                                adults,
                                children,
                                legacy,
                                true
                        )
                );
            }
        }

        return result;
    }

    private Map<String, Object> buildQuote(

            Long roomId,

            String number,

            String roomTypeName,

            BigDecimal baseRate,

            long nights,

            int guestCount,

            int adults,

            List<Integer> children,

            boolean legacy,

            boolean currentRoom
    ) {

        Map<String, Object> item =
                new LinkedHashMap<>();

        item.put("roomId", roomId);

        item.put("number", number);

        item.put("roomTypeName", roomTypeName);

        item.put("nights", nights);

        item.put("guestCount", guestCount);

        item.put("isCurrent", currentRoom);

        // Rezervarile vechi pastreaza tarifarea pe camera.
        if (legacy) {

            BigDecimal totalAmount =
                    baseRate.multiply(
                            BigDecimal.valueOf(nights)
                    );

            if (baseRate.precision() > 10
                    || totalAmount.precision() > 12) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Valoarea rezervarii depaseste limita monetara admisa."
                );
            }

            item.put("pricingPolicy", "LEGACY");

            item.put("standardRate", baseRate);

            item.put("appliedRate", baseRate);

            item.put("nightlyRate", baseRate);

            item.put("totalAmount", totalAmount);

            item.put("longStayDiscountApplied", false);

            item.put(
                    "longStayDiscountAmount",
                    new BigDecimal("0.00")
            );

            return item;
        }

        ReservationPricing.Quote quote;

        try {

            quote = ReservationPricing.calculate(
                    baseRate,
                    nights,
                    adults,
                    children
            );

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage()
            );
        }

        if (quote.nightlyRate().precision() > 10
                || quote.standardRate().precision() > 10
                || quote.totalAmount().precision() > 12
                || quote.adultsAmount().precision() > 12
                || quote.childrenAmount().precision() > 12
                || quote.longStayDiscountAmount().precision() > 12) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valoarea rezervarii depaseste limita monetara admisa."
            );
        }

        item.put("pricingPolicy", "DYNAMIC_V1");

        item.put("adultCount", quote.adults());

        item.put("childCount", quote.children());

        item.put("childAges", List.copyOf(children));

        item.put("standardRate", quote.standardRate());

        item.put("appliedRate", quote.appliedRate());

        item.put(
                "firstAdultNightlyRate",
                quote.firstAdultNightlyRate()
        );

        item.put(
                "additionalAdultNightlyRate",
                quote.additionalAdultNightlyRate()
        );

        item.put("adultsAmount", quote.adultsAmount());

        item.put("childrenAmount", quote.childrenAmount());

        item.put(
                "longStayDiscountApplied",
                quote.longStayDiscountApplied()
        );

        item.put(
                "totalBeforeLongStayDiscount",
                quote.totalBeforeLongStayDiscount()
        );

        item.put(
                "longStayDiscountAmount",
                quote.longStayDiscountAmount()
        );

        item.put("nightlyRate", quote.nightlyRate());

        item.put("totalAmount", quote.totalAmount());

        return item;
    }
}