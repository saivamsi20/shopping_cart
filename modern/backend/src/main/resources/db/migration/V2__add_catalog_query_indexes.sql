CREATE INDEX products_status_name_idx ON products (status, name, id);
CREATE INDEX products_status_price_idx ON products (status, price, name, id);
CREATE INDEX products_status_created_idx ON products (status, created_at DESC, id);
