package hotelstaffandguests.reservation;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReservationPricingTest {

    private static final BigDecimal BASE_RATE =
            new BigDecimal("275.00");

    private void assertMoney(
            String expected,
            BigDecimal actual
    ) {

        assertEquals(
                new BigDecimal(expected),
                actual
        );
    }

    // TEST 1 - Un adult, trei nopti.
    //Testul verifică dacă un adult, pentru trei nopți, la tariful de 275 RON, are un total de 825 RON
    @Test
    void shouldCalculateOneAdult() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                3,
                1,
                List.of()
        );

        assertMoney("275.00", quote.nightlyRate());
        assertMoney("825.00", quote.totalAmount());

        assertEquals(1, quote.totalGuests());
        assertFalse(quote.longStayDiscountApplied());
    }

    // TEST 2 - Doi adulti, trei nopti.
    @Test
    void shouldApplyAdditionalAdultDiscount() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                3,
                2,
                List.of()
        );

        assertMoney(
                "206.25",
                quote.additionalAdultNightlyRate()
        );

        assertMoney("481.25", quote.nightlyRate());
        assertMoney("1443.75", quote.totalAmount());

        assertEquals(2, quote.totalGuests());
    }

    // TEST 3 - Trei adulti, trei nopti.
    @Test
    void shouldCalculateThreeAdults() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                3,
                3,
                List.of()
        );

        assertMoney("687.50", quote.nightlyRate());
        assertMoney("2062.50", quote.totalAmount());

        assertEquals(3, quote.totalGuests());
    }

    // TEST 4 - Exact patru nopti, fara reducere.
    @Test
    void shouldNotApplyDiscountForFourNights() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                4,
                1,
                List.of()
        );

        assertFalse(quote.longStayDiscountApplied());

        assertMoney("275.00", quote.appliedRate());
        assertMoney("1100.00", quote.totalAmount());
        assertMoney("0.00", quote.longStayDiscountAmount());
    }

    // TEST 5 - Cinci nopti, tarif redus.
    @Test
    void shouldApplyDiscountForFiveNights() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                5,
                1,
                List.of()
        );

        assertTrue(quote.longStayDiscountApplied());

        assertMoney("235.00", quote.appliedRate());
        assertMoney("1175.00", quote.totalAmount());

        assertMoney(
                "1375.00",
                quote.totalBeforeLongStayDiscount()
        );

        assertMoney(
                "200.00",
                quote.longStayDiscountAmount()
        );
    }

    // TEST 6 - Doi adulti si reducere de sejur.
    @Test
    void shouldCombineAdultAndLongStayDiscounts() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                5,
                2,
                List.of()
        );

        assertMoney(
                "176.25",
                quote.additionalAdultNightlyRate()
        );

        assertMoney("411.25", quote.nightlyRate());
        assertMoney("2056.25", quote.totalAmount());

        assertMoney(
                "350.00",
                quote.longStayDiscountAmount()
        );
    }

    // TEST 7 - Copiii intre 0 si 5 ani sunt gratuiti.
    @Test
    void shouldAllowFreeAccommodationForYoungChildren() {

        for (int age = 0; age <= 5; age++) {

            var quote = ReservationPricing.calculate(
                    BASE_RATE,
                    3,
                    1,
                    List.of(age)
            );

            assertMoney("0.00", quote.childrenAmount());
            assertMoney("825.00", quote.totalAmount());

            // Copilul este inclus in capacitatea camerei.
            assertEquals(2, quote.totalGuests());
        }
    }

    // TEST 8 - Copiii intre 6 si 11 ani platesc 50%.
    @Test
    void shouldApplyChildDiscount() {

        for (int age = 6; age <= 11; age++) {

            var quote = ReservationPricing.calculate(
                    BASE_RATE,
                    3,
                    1,
                    List.of(age)
            );

            assertMoney("412.50", quote.childrenAmount());
            assertMoney("1237.50", quote.totalAmount());
        }
    }

    // TEST 9 - Copiii intre 12 si 17 ani platesc 75%.
    @Test
    void shouldApplyTeenDiscount() {

        for (int age = 12; age <= 17; age++) {

            var quote = ReservationPricing.calculate(
                    BASE_RATE,
                    3,
                    1,
                    List.of(age)
            );

            assertMoney("618.75", quote.childrenAmount());
            assertMoney("1443.75", quote.totalAmount());
        }
    }

    // TEST 10 - Familie: doi adulti si doi copii.
    @Test
    void shouldCalculateFamilyReservation() {

        var quote = ReservationPricing.calculate(
                BASE_RATE,
                5,
                2,
                List.of(4, 9)
        );

        assertEquals(2, quote.adults());
        assertEquals(2, quote.children());
        assertEquals(4, quote.totalGuests());

        assertMoney("2056.25", quote.adultsAmount());
        assertMoney("587.50", quote.childrenAmount());

        assertMoney("528.75", quote.nightlyRate());
        assertMoney("2643.75", quote.totalAmount());

        assertMoney(
                "3093.75",
                quote.totalBeforeLongStayDiscount()
        );

        assertMoney(
                "450.00",
                quote.longStayDiscountAmount()
        );
    }

    // TEST 11 - Reducere proportionala pentru alt tip de camera.
    @Test
    void shouldApplyProportionalDiscountForOtherRoomTypes() {

        var quote = ReservationPricing.calculate(
                new BigDecimal("550.00"),
                5,
                1,
                List.of()
        );

        assertMoney("470.00", quote.appliedRate());
        assertMoney("2350.00", quote.totalAmount());
    }

    // TEST 12 - Rezervarea necesita cel putin un adult.
    @Test
    void shouldRejectReservationWithoutAdults() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        3,
                        0,
                        List.of(8)
                )
        );
    }

    // TEST 13 - Sejur cu durata invalida.
    @Test
    void shouldRejectInvalidStayDuration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        0,
                        1,
                        List.of()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        -1,
                        1,
                        List.of()
                )
        );
    }

    // TEST 14 - Tarife de baza invalide.
    @Test
    void shouldRejectInvalidBaseRate() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        new BigDecimal("-100.00"),
                        3,
                        1,
                        List.of()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        null,
                        3,
                        1,
                        List.of()
                )
        );
    }

    // TEST 15 - Varste invalide pentru copii.
    @Test
    void shouldRejectInvalidChildAges() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        3,
                        1,
                        List.of(-1)
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        3,
                        1,
                        List.of(18)
                )
        );
    }

    // TEST 16 - Lista varstelor lipseste.
    @Test
    void shouldRejectNullChildrenList() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        3,
                        1,
                        null
                )
        );
    }

    // TEST 17 - Varsta unui copil nu este completata.
    @Test
    void shouldRejectMissingChildAge() {

        assertThrows(
                IllegalArgumentException.class,
                () -> ReservationPricing.calculate(
                        BASE_RATE,
                        3,
                        1,
                        Arrays.asList(5, null)
                )
        );
    }

    // TEST 18 - Rotunjirea corecta la doi zecimali.
    @Test
    void shouldRoundMonetaryValuesCorrectly() {

        var quote = ReservationPricing.calculate(
                new BigDecimal("199.99"),
                1,
                2,
                List.of(8)
        );

        assertMoney(
                "149.99",
                quote.additionalAdultNightlyRate()
        );

        assertMoney("100.00", quote.childrenAmount());
        assertMoney("449.98", quote.totalAmount());
    }
}