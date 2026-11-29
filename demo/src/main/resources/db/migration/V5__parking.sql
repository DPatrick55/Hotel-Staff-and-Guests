CREATE TABLE parking_spaces (
    number INT PRIMARY KEY,
    nightly_rate DECIMAL(10,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (number > 0),
    CHECK (nightly_rate >= 0)
);

INSERT INTO parking_spaces (number, nightly_rate) VALUES
    (1,25.00),(2,25.00),(3,25.00),(4,25.00),
    (5,25.00),(6,25.00),(7,25.00),(8,25.00),
    (9,25.00),(10,25.00),(11,25.00),(12,25.00);

CREATE TABLE parking_bookings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    reservation_id BIGINT NOT NULL,
    guest_id BIGINT NOT NULL,
    space_number INT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    nightly_rate DECIMAL(10,2) NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at TIMESTAMP NULL,

    CONSTRAINT fk_parking_reservation
        FOREIGN KEY (reservation_id) REFERENCES reservations(id),

    CONSTRAINT fk_parking_guest
        FOREIGN KEY (guest_id) REFERENCES guests(id),

    CONSTRAINT fk_parking_space
        FOREIGN KEY (space_number) REFERENCES parking_spaces(number),

    CHECK (start_date < end_date),
    CHECK (nightly_rate >= 0),
    CHECK (total_amount >= 0),
    CHECK (status IN ('ACTIVE','CANCELLED','RELEASED')),

    INDEX idx_parking_availability
        (space_number, status, start_date, end_date),

    INDEX idx_parking_reservation (reservation_id, status),
    INDEX idx_parking_guest (guest_id, id)
);