package hotelstaffandguests.reservation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class ReservationPricing {

    // Reducerea se activeaza pentru sejururi
    // de minimum 5 nopti.
    public static final int LONG_STAY_MIN_NIGHTS = 5;

    // Tarife de referinta pentru reducerea de sejur.
    private static final BigDecimal STANDARD_REFERENCE =
            new BigDecimal("275.00");

    private static final BigDecimal DISCOUNT_REFERENCE =
            new BigDecimal("235.00");

    // Adult suplimentar: 75% din tarif.
    private static final BigDecimal EXTRA_ADULT_FACTOR =
            new BigDecimal("0.75");

    // Copil intre 6 si 11 ani: 50%.
    private static final BigDecimal CHILD_FACTOR =
            new BigDecimal("0.50");

    // Copil intre 12 si 17 ani: 75%.
    private static final BigDecimal TEEN_FACTOR =
            new BigDecimal("0.75");

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private ReservationPricing() {
    }

    // Structura rezultatului calculului.
    public record Quote(

            long nights,

            int adults,

            int children,

            int totalGuests,

            BigDecimal standardRate,

            BigDecimal appliedRate,

            BigDecimal firstAdultNightlyRate,

            BigDecimal additionalAdultNightlyRate,

            BigDecimal adultsAmount,

            BigDecimal childrenAmount,

            BigDecimal nightlyRate,

            BigDecimal totalBeforeLongStayDiscount,

            BigDecimal longStayDiscountAmount,

            BigDecimal totalAmount,

            boolean longStayDiscountApplied

    ) {
    }

    // Rotunjirea sumelor monetare la doua zecimale.
    private static BigDecimal money(BigDecimal value) {

        return value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    // ==============================
    // TARIF PENTRU SEJUR
    // ==============================

    private static BigDecimal calculateAppliedRate(
            BigDecimal baseRate,
            long nights
    ) {

        if (nights >= LONG_STAY_MIN_NIGHTS) {

            return baseRate
                    .multiply(DISCOUNT_REFERENCE)
                    .divide(
                            STANDARD_REFERENCE,
                            2,
                            RoundingMode.HALF_UP
                    );
        }

        return money(baseRate);
    }

    // ==============================
    // TARIF COPII
    // ==============================

    public static BigDecimal calculateChildNightlyRate(
            BigDecimal appliedRate,
            int age
    ) {

        if (
                appliedRate == null ||
                        appliedRate.signum() < 0
        ) {

            throw new IllegalArgumentException(
                    "Tariful este invalid."
            );
        }

        if (age < 0 || age > 17) {

            throw new IllegalArgumentException(
                    "Varsta copilului trebuie sa fie intre 0 si 17 ani."
            );
        }

        // Copiii intre 0 si 5 ani beneficiaza
        // de cazare gratuita.
        if (age <= 5) {

            return ZERO;
        }

        // Copiii intre 6 si 11 ani.
        if (age <= 11) {

            return money(
                    appliedRate.multiply(CHILD_FACTOR)
            );
        }

        // Copiii intre 12 si 17 ani.
        return money(
                appliedRate.multiply(TEEN_FACTOR)
        );
    }

    // ==============================
    // CALCUL TARIF ADULTI
    // ==============================

    private static BigDecimal calculateAdultsNightly(
            BigDecimal rate,
            int adults
    ) {

        BigDecimal additionalAdultRate = money(
                rate.multiply(EXTRA_ADULT_FACTOR)
        );

        BigDecimal additionalAdultsAmount =
                additionalAdultRate.multiply(
                        BigDecimal.valueOf(adults - 1L)
                );

        return money(
                rate.add(additionalAdultsAmount)
        );
    }

    // ==============================
    // CALCUL TARIF COPII
    // ==============================

    private static BigDecimal calculateChildrenNightly(
            BigDecimal rate,
            List<Integer> childrenAges
    ) {

        BigDecimal total = ZERO;

        for (Integer age : childrenAges) {

            total = total.add(
                    calculateChildNightlyRate(rate, age)
            );
        }

        return money(total);
    }

    // ==============================
    // CALCUL COMPLET REZERVARE
    // ==============================

    public static Quote calculate(

            BigDecimal baseRate,

            long nights,

            int adults,

            List<Integer> childrenAges

    ) {

        // Validarea tarifului de baza.
        if (
                baseRate == null ||
                        baseRate.signum() < 0
        ) {

            throw new IllegalArgumentException(
                    "Tariful de baza este invalid."
            );
        }

        // Validarea duratei sejurului.
        if (nights < 1) {

            throw new IllegalArgumentException(
                    "Sejurul trebuie sa aiba minimum o noapte."
            );
        }

        // Este necesar cel putin un adult.
        if (adults < 1) {

            throw new IllegalArgumentException(
                    "Rezervarea trebuie sa includa cel putin un adult."
            );
        }

        if (childrenAges == null) {

            throw new IllegalArgumentException(
                    "Lista varstelor copiilor este obligatorie."
            );
        }

        for (Integer age : childrenAges) {

            if (age == null || age < 0 || age > 17) {

                throw new IllegalArgumentException(
                        "Varsta fiecarui copil trebuie sa fie intre 0 si 17 ani."
                );
            }
        }

        BigDecimal standardRate = money(baseRate);

        BigDecimal appliedRate = calculateAppliedRate(
                standardRate,
                nights
        );

        boolean discountApplied =
                nights >= LONG_STAY_MIN_NIGHTS;

        BigDecimal additionalAdultRate = money(
                appliedRate.multiply(EXTRA_ADULT_FACTOR)
        );

        BigDecimal adultsNightly =
                calculateAdultsNightly(
                        appliedRate,
                        adults
                );

        BigDecimal childrenNightly =
                calculateChildrenNightly(
                        appliedRate,
                        childrenAges
                );

        // Tariful total pe noapte pentru toti oaspetii.
        BigDecimal nightlyRate = money(
                adultsNightly.add(childrenNightly)
        );

        BigDecimal nightsValue =
                BigDecimal.valueOf(nights);

        BigDecimal adultsAmount = money(
                adultsNightly.multiply(nightsValue)
        );

        BigDecimal childrenAmount = money(
                childrenNightly.multiply(nightsValue)
        );

        // Costul complet al cazarii.
        BigDecimal totalAmount = money(
                adultsAmount.add(childrenAmount)
        );

        // Calculam pretul fara reducerea de sejur.
        BigDecimal standardAdultsNightly =
                calculateAdultsNightly(
                        standardRate,
                        adults
                );

        BigDecimal standardChildrenNightly =
                calculateChildrenNightly(
                        standardRate,
                        childrenAges
                );

        BigDecimal totalBeforeDiscount = money(
                standardAdultsNightly
                        .add(standardChildrenNightly)
                        .multiply(nightsValue)
        );

        BigDecimal discountAmount = money(
                totalBeforeDiscount.subtract(totalAmount)
        );

        return new Quote(

                nights,

                adults,

                childrenAges.size(),

                Math.addExact(adults, childrenAges.size()),

                standardRate,

                appliedRate,

                appliedRate,

                additionalAdultRate,

                adultsAmount,

                childrenAmount,

                nightlyRate,

                totalBeforeDiscount,

                discountAmount,

                totalAmount,

                discountApplied
        );
    }
}