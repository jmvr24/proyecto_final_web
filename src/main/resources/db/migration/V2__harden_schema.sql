-- Align database constraints with JPA entity contracts and add foreign-key indexes.
-- Runs identically on both fresh V1 databases and baselined legacy databases.

ALTER TABLE users
    ALTER COLUMN role SET NOT NULL;

ALTER TABLE orders
    ADD CONSTRAINT uk_orders_transaction_id UNIQUE (transaction_id);

CREATE INDEX IF NOT EXISTS idx_addresses_user_id ON addresses (user_id);
CREATE INDEX IF NOT EXISTS idx_orders_user_id ON orders (user_id);
CREATE INDEX IF NOT EXISTS idx_orders_address_id ON orders (address_id);
CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON order_items (order_id);
CREATE INDEX IF NOT EXISTS idx_order_items_product_id ON order_items (product_id);
