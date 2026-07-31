CREATE TABLE payments (
    payment_id  VARCHAR(64) PRIMARY KEY,
    order_id    VARCHAR(64) NOT NULL,
    customer_id VARCHAR(64) NOT NULL,
    amount      NUMERIC(12,2) NOT NULL,
    status      VARCHAR(16) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_payments_order_id ON payments (order_id);
