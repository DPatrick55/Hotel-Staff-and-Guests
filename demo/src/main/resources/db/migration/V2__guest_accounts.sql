ALTER TABLE user_accounts

    MODIFY COLUMN employee_id BIGINT NULL,

    ADD COLUMN guest_id BIGINT NULL,

    ADD CONSTRAINT uq_user_accounts_guest
    UNIQUE (guest_id),

    ADD CONSTRAINT fk_user_accounts_guest
    FOREIGN KEY (guest_id)
    REFERENCES guests (id),

    ADD CONSTRAINT chk_user_accounts_owner
    CHECK (
    (
    role IN ('ADMIN', 'RECEPTIONIST', 'STAFF')
    AND employee_id IS NOT NULL
    AND guest_id IS NULL
    )
    OR
    (
    role = 'GUEST'
    AND employee_id IS NULL
    AND guest_id IS NOT NULL
    )
    );