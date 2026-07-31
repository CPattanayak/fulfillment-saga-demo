CREATE TABLE shipments (
    shipment_id     VARCHAR(64) PRIMARY KEY,
    order_id        VARCHAR(64) NOT NULL,
    warehouse_id    VARCHAR(64) NOT NULL,
    carrier         VARCHAR(32) NOT NULL,
    tracking_number VARCHAR(64) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_shipments_order_id ON shipments (order_id);
