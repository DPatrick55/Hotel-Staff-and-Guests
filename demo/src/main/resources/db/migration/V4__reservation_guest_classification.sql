-- V4 - Clasificarea individuala a oaspetilor.
-- Datele rezervarilor anterioare sunt pastrate.

ALTER TABLE reservation_guests

    ADD COLUMN participant_type VARCHAR(20)
        NOT NULL DEFAULT 'UNCLASSIFIED',

    ADD COLUMN child_age INT NULL,

    ADD CONSTRAINT chk_reservation_guest_classification
    CHECK (

        (
            participant_type = 'UNCLASSIFIED'
            AND child_age IS NULL
        )

        OR

        (
            participant_type = 'ADULT'
            AND child_age IS NULL
        )

        OR

        (
            participant_type = 'CHILD'
            AND child_age IS NOT NULL
            AND child_age >= 0
            AND child_age <= 17
        )
    );