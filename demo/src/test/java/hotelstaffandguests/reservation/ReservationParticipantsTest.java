package hotelstaffandguests.reservation;

import hotelstaffandguests.guest.Guest;
import hotelstaffandguests.guest.GuestService;
import hotelstaffandguests.guest.dto.GuestRequest;
import hotelstaffandguests.reservation.dto.ReservationCreateRequest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "bootstrap.enabled=false",
        "spring.datasource.url=jdbc:mysql://localhost:3306/hotel_staff_guests_t01",
        "spring.flyway.url=jdbc:mysql://localhost:3306/hotel_staff_guests_t01"
})
@ActiveProfiles("t01")
class ReservationParticipantsTest {

    @Autowired private JdbcTemplate jdbc;

    @Autowired private PlatformTransactionManager transactionManager;

    @Autowired private ReservationService service;

    @Autowired private GuestService guestService;

    private Long hotelId, roomTypeId, roomId;
    private Long adultId, childId, otherId;

    private LocalDate checkIn;

    private boolean fixtureCommitted;

    private static final String PHONE = "0700000000";

    private void assertTestDatabase() {

        assertEquals(
                "hotel_staff_guests_t01",
                jdbc.queryForObject(
                        "SELECT DATABASE()",
                        String.class
                ),
                "Testele nu pot scrie in alta baza de date."
        );
    }

    private Long insert(String sql, Object... args) {

        assertEquals(1, jdbc.update(sql, args));

        return java.util.Objects.requireNonNull(
                jdbc.queryForObject(
                        "SELECT LAST_INSERT_ID()",
                        Long.class
                )
        );
    }

    @BeforeEach
    void prepareIndependentData() {

        assertTestDatabase();

        checkIn = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(30);

        String tag = UUID.randomUUID().toString();

        new TransactionTemplate(transactionManager)
                .executeWithoutResult(tx -> {

            hotelId = insert("""
                    INSERT INTO hotels(name,address,phone,timezone)
                    VALUES (?, ?, ?, ?)
                    """,
                    "SCD test " + tag,
                    "Adresa test",
                    PHONE,
                    "Europe/Bucharest"
            );

            roomTypeId = insert("""
                    INSERT INTO room_types(hotel_id,name,capacity,base_rate)
                    VALUES (?,?,?,?)
                    """,
                    hotelId,
                    "Participant test",
                    4,
                    new BigDecimal("275.00")
            );

            roomId = insert("""
                    INSERT INTO rooms(hotel_id,room_type_id,number,floor,
                         operational_status,cleaning_status,version)
                    VALUES (?,?,?,1,'ACTIVE','CLEAN',0)
                    """,
                    hotelId,
                    roomTypeId,
                    "T01"
            );

            adultId = guestService.create(
                    new GuestRequest(
                            "Adult",
                            "Test",
                            "scd-" + tag + "@example.invalid",
                            PHONE
                    )
            ).getId();

            childId = guestService.create(
                    new GuestRequest(
                            "Copil",
                            "Test",
                            null,
                            PHONE
                    )
            ).getId();

            otherId = guestService.create(
                    new GuestRequest(
                            "Alt",
                            "Test",
                            null,
                            PHONE
                    )
            ).getId();
        });

        fixtureCommitted = true;
    }

    @AfterEach
    void removeOnlyOwnData() {

        if (!fixtureCommitted) {
            return;
        }

        assertTestDatabase();

        new TransactionTemplate(transactionManager)
                .executeWithoutResult(tx -> {

            if (roomId != null) {

                jdbc.update("""
                        DELETE FROM notifications
                        WHERE entity_type='RESERVATION'
                        AND entity_id IN (
                            SELECT id FROM reservations
                            WHERE room_id=?
                        )
                        """, roomId);

                jdbc.update("""
                        DELETE FROM reservation_guests
                        WHERE reservation_id IN (
                            SELECT id FROM reservations
                            WHERE room_id=?
                        )
                        """, roomId);

                jdbc.update(
                        "DELETE FROM reservations WHERE room_id=?",
                        roomId
                );

                jdbc.update(
                        "DELETE FROM rooms WHERE id=? AND hotel_id=?",
                        roomId,
                        hotelId
                );
            }

            if (roomTypeId != null) {
                jdbc.update(
                        "DELETE FROM room_types WHERE id=? AND hotel_id=?",
                        roomTypeId,
                        hotelId
                );
            }

            if (adultId != null) {
                jdbc.update(
                        "DELETE FROM guests WHERE id=?",
                        adultId
                );
            }

            if (childId != null) {
                jdbc.update(
                        "DELETE FROM guests WHERE id=?",
                        childId
                );
            }

            if (otherId != null) {
                jdbc.update(
                        "DELETE FROM guests WHERE id=?",
                        otherId
                );
            }

            if (hotelId != null) {
                jdbc.update(
                        "DELETE FROM hotels WHERE id=?",
                        hotelId
                );
            }
        });
    }

    private ReservationCreateRequest request(int age) {

        var r = new ReservationCreateRequest();

        r.setRoomId(roomId);
        r.setPrimaryGuestId(adultId);
        r.setGuestIds(List.of(adultId, childId));

        r.setCheckIn(checkIn);
        r.setCheckOut(checkIn.plusDays(2));

        r.setAdultCount(1);
        r.setChildAges(List.of(age));
        r.setChildGuestAges(Map.of(childId, age));

        return r;
    }

    private ReservationUpdateRequest updateRequest(
            Long id,
            int age
    ) {

        var r = new ReservationUpdateRequest();

        r.setRoomId(roomId);
        r.setPrimaryGuestId(adultId);
        r.setGuestIds(List.of(adultId, childId));

        r.setCheckIn(checkIn);
        r.setCheckOut(checkIn.plusDays(2));

        r.setExpectedVersion(version(id));

        r.setAdultCount(1);
        r.setChildAges(List.of(age));
        r.setChildGuestAges(Map.of(childId, age));

        return r;
    }

    private Long version(Long id) {

        return jdbc.queryForObject(
                "SELECT version FROM reservations WHERE id=?",
                Long.class,
                id
        );
    }

    private void money(
            String expected,
            String column,
            Long id
    ) {

        BigDecimal actual = jdbc.queryForObject(
                "SELECT " + column +
                        " FROM reservations WHERE id=?",
                BigDecimal.class,
                id
        );

        assertNotNull(actual);

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual),
                column
        );
    }

    private void participant(
            Long id,
            Long guestId,
            String type,
            Integer age
    ) {

        var row = jdbc.queryForMap("""
                SELECT participant_type, child_age
                FROM reservation_guests
                WHERE reservation_id=? AND guest_id=?
                """, id, guestId);

        assertEquals(
                type,
                row.get("participant_type")
        );

        Object stored = row.get("child_age");

        assertEquals(
                age,
                stored == null
                        ? null
                        : ((Number) stored).intValue()
        );
    }

    private int reservationCount() {

        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservations WHERE room_id=?",
                Integer.class,
                roomId
        );
    }

    private void badCreate(
            ReservationCreateRequest r,
            String reason
    ) {

        var ex = assertThrows(
                ResponseStatusException.class,
                () -> service.create(r)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                ex.getStatusCode()
        );

        assertEquals(reason, ex.getReason());

        assertEquals(0, reservationCount());

        assertEquals(
                0,
                jdbc.queryForObject("""
                        SELECT COUNT(*) FROM reservation_guests
                        WHERE guest_id IN (?,?,?)
                        """,
                        Integer.class,
                        adultId,
                        childId,
                        otherId
                )
        );
    }

    @Test
    void persistsAdultChildAndDetails() {

        Long id = service.create(request(8)).getId();

        participant(id, adultId, "ADULT", null);

        participant(id, childId, "CHILD", 8);

        money("825.00", "total_amount", id);
        money("550.00", "adults_amount", id);
        money("275.00", "children_amount", id);

        var details = service.getById(id);

        assertEquals(
                "DYNAMIC_V1",
                details.get("pricingPolicy")
        );

        assertEquals(
                List.of(8),
                details.get("childAges")
        );

        assertEquals(
                1,
                details.get("adultCount")
        );

        var participants =
                (List<?>) details.get("participants");

        assertEquals(2, participants.size());

        var adult = participants.stream()
                .map(x -> (Map<?, ?>) x)
                .filter(x -> adultId.equals(x.get("guestId")))
                .findFirst()
                .orElseThrow();

        var child = participants.stream()
                .map(x -> (Map<?, ?>) x)
                .filter(x -> childId.equals(x.get("guestId")))
                .findFirst()
                .orElseThrow();

        assertEquals(
                "ADULT",
                adult.get("participantType")
        );

        assertEquals(
                true,
                adult.get("primary")
        );

        assertNull(adult.get("childAge"));

        assertEquals(
                "CHILD",
                child.get("participantType")
        );

        assertEquals(
                false,
                child.get("primary")
        );

        assertEquals(
                8,
                child.get("childAge")
        );
    }

    @Test
    void mapsTwoChildrenByIdentityNotListOrder() {

        var r = request(8);

        r.setGuestIds(
                List.of(adultId, childId, otherId)
        );

        r.setChildAges(
                List.of(12, 8)
        );

        r.setChildGuestAges(
                Map.of(childId, 8, otherId, 12)
        );

        Long id = service.create(r).getId();

        participant(id, adultId, "ADULT", null);

        participant(id, childId, "CHILD", 8);

        participant(id, otherId, "CHILD", 12);

        money("1237.50", "total_amount", id);
    }

    @Test
    void acceptsAdultsOnlyWithoutChildMap() {

        var r = request(8);

        r.setAdultCount(2);

        r.setChildAges(List.of());

        r.setChildGuestAges(null);

        Long id = service.create(r).getId();

        participant(id, adultId, "ADULT", null);

        participant(id, childId, "ADULT", null);

        money("962.50", "total_amount", id);
    }

    @Test
    void acceptsSharedContactAndFreeChild() {

        Guest adult = guestService.findById(adultId);

        Guest child = guestService.findById(childId);

        assertEquals(
                adult.getPhone(),
                child.getPhone()
        );

        assertNull(child.getEmail());

        Long id = service.create(request(4)).getId();

        participant(id, childId, "CHILD", 4);

        money("0.00", "children_amount", id);

        money("550.00", "total_amount", id);
    }

    @Test
    void rejectsMissingChildAssociation() {

        var r = request(8);

        r.setChildGuestAges(null);

        badCreate(
                r,
                "Fiecare copil trebuie asociat unui oaspete distinct."
        );
    }

    @Test
    void rejectsChildAsPrimaryGuest() {

        var r = request(8);

        r.setChildGuestAges(
                Map.of(adultId, 8)
        );

        badCreate(
                r,
                "Titularul rezervarii trebuie sa fie adult."
        );
    }

    @Test
    void rejectsChildOutsideSelectedGuests() {

        var r = request(8);

        r.setChildGuestAges(
                Map.of(otherId, 8)
        );

        badCreate(
                r,
                "Copilul trebuie inclus in lista oaspetilor."
        );
    }

    @Test
    void rejectsAgeDifferentFromPricing() {

        var r = request(8);

        r.setChildGuestAges(
                Map.of(childId, 12)
        );

        badCreate(
                r,
                "Varstele individuale nu corespund tarifarii."
        );
    }

    @Test
    void rejectsInvalidAgeInIndividualMap() {

        var r = request(8);

        r.setChildGuestAges(
                Map.of(childId, 18)
        );

        badCreate(
                r,
                "Varsta copilului trebuie sa fie intre 0 si 17 ani."
        );
    }

    @Test
    void rejectsDuplicateGuests() {

        var r = request(8);

        r.setGuestIds(
                List.of(adultId, childId, childId)
        );

        badCreate(
                r,
                "Lista contine oaspeti duplicati."
        );
    }

    @Test
    void updatesChildAgePriceAndVersion() {

        Long id = service.create(request(8)).getId();

        long oldVersion = version(id);

        service.update(
                id,
                updateRequest(id, 12)
        );

        assertTrue(
                version(id) > oldVersion
        );

        participant(id, adultId, "ADULT", null);

        participant(id, childId, "CHILD", 12);

        assertEquals(
                List.of(12),
                service.getById(id).get("childAges")
        );

        money("481.25", "nightly_rate", id);

        money("412.50", "children_amount", id);

        money("962.50", "total_amount", id);

        assertEquals(
                1,
                reservationCount()
        );
    }

    @Test
    void invalidUpdateRollsBackAlreadyChangedPricing() {

        Long id = service.create(request(8)).getId();

        long oldVersion = version(id);

        var r = updateRequest(id, 12);

        r.setChildGuestAges(
                Map.of(childId, 8)
        );

        var ex = assertThrows(
                ResponseStatusException.class,
                () -> service.update(id, r)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                ex.getStatusCode()
        );

        assertEquals(
                "Varstele individuale nu corespund tarifarii.",
                ex.getReason()
        );

        assertEquals(
                oldVersion,
                version(id).longValue()
        );

        participant(id, adultId, "ADULT", null);

        participant(id, childId, "CHILD", 8);

        assertEquals(
                List.of(8),
                service.getById(id).get("childAges")
        );

        money("412.50", "nightly_rate", id);

        money("275.00", "children_amount", id);

        money("825.00", "total_amount", id);

        assertEquals(
                1,
                reservationCount()
        );
    }

    @Test
    void legacyUpdateKeepsUnclassifiedParticipantsAndRoomPricing() {

        Long id = new TransactionTemplate(transactionManager)
                .execute(tx -> {

            Long legacyId = insert("""
                    INSERT INTO reservations(
                        hotel_id,room_id,primary_guest_id,
                        check_in,check_out,guest_count,
                        nightly_rate,total_amount,
                        status,version,created_at,pricing_policy
                    )
                    VALUES (
                        ?,?,?,?,?,2,275.00,550.00,
                        'CONFIRMED',0,UTC_TIMESTAMP(),'LEGACY'
                    )
                    """,
                    hotelId,
                    roomId,
                    adultId,
                    checkIn,
                    checkIn.plusDays(2)
            );

            for (Long guestId : List.of(adultId, childId)) {

                jdbc.update("""
                        INSERT INTO reservation_guests(
                            reservation_id,
                            guest_id,
                            registered_at
                        )
                        VALUES (?,?,UTC_TIMESTAMP())
                        """,
                        legacyId,
                        guestId
                );
            }

            return legacyId;
        });

        var r = updateRequest(id, 8);

        r.setAdultCount(null);

        r.setChildAges(null);

        r.setChildGuestAges(null);

        r.setCheckOut(
                checkIn.plusDays(3)
        );

        service.update(id, r);

        participant(
                id,
                adultId,
                "UNCLASSIFIED",
                null
        );

        participant(
                id,
                childId,
                "UNCLASSIFIED",
                null
        );

        assertEquals(
                "LEGACY",
                service.getById(id).get("pricingPolicy")
        );

        assertNull(
                service.getById(id).get("childAges")
        );

        money(
                "825.00",
                "total_amount",
                id
        );
    }

    @Test
    void databaseRejectsInvalidChildClassification() {

        Long id = service.create(request(8)).getId();

        var ex = assertThrows(
                DataAccessException.class,
                () -> jdbc.update("""
                        UPDATE reservation_guests
                        SET child_age=18
                        WHERE reservation_id=?
                        AND guest_id=?
                        """,
                        id,
                        childId
                )
        );

        assertTrue(
                ex.getMostSpecificCause()
                        .getMessage()
                        .contains(
                            "chk_reservation_guest_classification"
                        ),
                ex.toString()
        );

        participant(id, childId, "CHILD", 8);
    }
}
