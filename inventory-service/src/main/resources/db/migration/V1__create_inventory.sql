CREATE TABLE warehouses (
    warehouse_id VARCHAR(64) PRIMARY KEY,
    name         VARCHAR(128) NOT NULL,
    latitude     DOUBLE PRECISION NOT NULL,
    longitude    DOUBLE PRECISION NOT NULL
);

CREATE TABLE warehouse_stock (
    warehouse_id  VARCHAR(64) NOT NULL REFERENCES warehouses(warehouse_id),
    sku           VARCHAR(64) NOT NULL,
    available_qty INT NOT NULL DEFAULT 0,
    reserved_qty  INT NOT NULL DEFAULT 0,
    version       INT NOT NULL DEFAULT 0,
    PRIMARY KEY (warehouse_id, sku)
);

CREATE INDEX idx_stock_sku ON warehouse_stock (sku);

CREATE TABLE reservations (
    reservation_id VARCHAR(64) PRIMARY KEY,
    order_id       VARCHAR(64) NOT NULL,
    warehouse_id   VARCHAR(64) NOT NULL,
    items_json     TEXT NOT NULL,
    status         VARCHAR(16) NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_reservations_status_expiry ON reservations (status, expires_at);

-- Seed data for local testing
INSERT INTO warehouses (warehouse_id, name, latitude, longitude) VALUES
    ('wh-bengaluru', 'Bengaluru fulfillment center', 12.9716, 77.5946),
    ('wh-mumbai',    'Mumbai fulfillment center',    19.0760, 72.8777),
    ('wh-delhi',     'Delhi fulfillment center',     28.7041, 77.1025);

INSERT INTO warehouse_stock (warehouse_id, sku, available_qty) VALUES
    ('wh-bengaluru', 'SKU-1001', 50),
    ('wh-bengaluru', 'SKU-1002', 0),
    ('wh-mumbai',    'SKU-1001', 20),
    ('wh-mumbai',    'SKU-1002', 30),
    ('wh-delhi',     'SKU-1001', 10),
    ('wh-delhi',     'SKU-1002', 15);
