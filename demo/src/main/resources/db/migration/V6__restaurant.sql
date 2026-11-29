CREATE TABLE restaurant_products (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(50) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (price >= 0)
);

INSERT INTO restaurant_products (name,category,price) VALUES
    ('Omleta cu legume','Mic dejun',25.00),
    ('Croissant cu unt','Mic dejun',12.00),
    ('Supa crema de legume','Supe',24.00),
    ('Pizza Margherita','Fel principal',38.00),
    ('Paste Carbonara','Fel principal',42.00),
    ('Piept de pui cu garnitura','Fel principal',45.00),
    ('Salata Caesar','Salate',32.00),
    ('Clatite cu ciocolata','Desert',22.00),
    ('Apa minerala','Bauturi',8.00),
    ('Cafea espresso','Bauturi',10.00),
    ('Limonada','Bauturi',18.00),
    ('Suc de portocale','Bauturi',16.00);

CREATE TABLE restaurant_orders (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    reservation_id BIGINT NOT NULL,
    guest_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL UNIQUE,
    delivery_mode VARCHAR(20) NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (reservation_id) REFERENCES reservations(id),
    FOREIGN KEY (guest_id) REFERENCES guests(id),
    FOREIGN KEY (task_id) REFERENCES tasks(id),

    CHECK (delivery_mode IN ('ROOM','RESTAURANT')),
    CHECK (total_amount >= 0),

    INDEX idx_restaurant_guest (guest_id,id)
);

CREATE TABLE restaurant_order_items (
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,

    PRIMARY KEY (order_id,product_id),

    FOREIGN KEY (order_id) REFERENCES restaurant_orders(id),
    FOREIGN KEY (product_id) REFERENCES restaurant_products(id),

    CHECK (quantity BETWEEN 1 AND 10),
    CHECK (unit_price >= 0)
);