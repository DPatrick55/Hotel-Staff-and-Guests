-- V3 - Tarifare dinamica pentru rezervari.
-- Rezervarile existente isi pastreaza preturile.

ALTER TABLE reservations

    ADD COLUMN pricing_policy VARCHAR(20)
        NOT NULL DEFAULT 'LEGACY',

    ADD COLUMN adult_count INT NULL,

    ADD COLUMN child_ages JSON NULL,

    ADD COLUMN base_rate_snapshot DECIMAL(10, 2) NULL,

    ADD COLUMN adults_amount DECIMAL(12, 2) NULL,

    ADD COLUMN children_amount DECIMAL(12, 2) NULL,

    ADD COLUMN long_stay_discount_amount
        DECIMAL(12, 2) NULL,

    ADD CONSTRAINT chk_reservation_pricing
    CHECK (

        (
            pricing_policy = 'LEGACY'

            AND adult_count IS NULL

            AND child_ages IS NULL

            AND base_rate_snapshot IS NULL

            AND adults_amount IS NULL

            AND children_amount IS NULL

            AND long_stay_discount_amount IS NULL
        )

        OR

        (
            pricing_policy = 'DYNAMIC_V1'

            AND adult_count IS NOT NULL

            AND adult_count >= 1

            AND adult_count <= guest_count

            AND child_ages IS NOT NULL

            AND base_rate_snapshot IS NOT NULL

            AND base_rate_snapshot >= 0

            AND adults_amount IS NOT NULL

            AND adults_amount >= 0

            AND children_amount IS NOT NULL

            AND children_amount >= 0

            AND long_stay_discount_amount IS NOT NULL

            AND long_stay_discount_amount >= 0

            AND total_amount =
                adults_amount + children_amount
        )
    );