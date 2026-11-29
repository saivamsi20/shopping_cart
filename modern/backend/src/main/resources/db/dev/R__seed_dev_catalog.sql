INSERT INTO categories (id, parent_id, slug, name, description, active, created_at, updated_at)
VALUES
    ('10000000-0000-0000-0000-000000000001', NULL, 'audio', 'Audio', 'Audio products for local development.', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000002', NULL, 'smart-home', 'Smart Home', 'Smart home products for local development.', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('10000000-0000-0000-0000-000000000003', NULL, 'kitchen', 'Kitchen', 'Kitchen products for local development.', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO products (id, category_id, sku, slug, name, description, brand, price, currency, status, created_at, updated_at)
VALUES
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'DEV-HEADPHONES-001', 'dev-wireless-headphones', 'Development Wireless Headphones', 'Placeholder catalog item. No real brand or supplier is represented.', 'Demo', 6999.00, 'INR', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000002', 'DEV-LAMP-001', 'dev-smart-lamp', 'Development Smart Lamp', 'Placeholder catalog item. No real brand or supplier is represented.', 'Demo', 3199.00, 'INR', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000003', 'DEV-AIR-FRYER-001', 'development-air-fryer-sample-001', 'Air Fryer', 'Placeholder catalog item. No real brand or supplier is represented.', 'Demo', 5499.00, 'INR', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (sku) DO UPDATE SET
    slug = EXCLUDED.slug,
    price = EXCLUDED.price,
    currency = EXCLUDED.currency,
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO product_attributes (id, product_id, attribute_name, attribute_value, created_at, updated_at)
VALUES
    ('30000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'color', 'black', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('30000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002', 'color', 'warm-white', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (product_id, attribute_name) DO NOTHING;

INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at)
VALUES
    ('20000000-0000-0000-0000-000000000001', 12, 0, 0, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000002', 8, 0, 0, CURRENT_TIMESTAMP),
    ('20000000-0000-0000-0000-000000000003', 6, 0, 0, CURRENT_TIMESTAMP)
ON CONFLICT (product_id) DO NOTHING;

INSERT INTO product_images (id, product_id, storage_key, content_type, alt_text, display_order, created_at, updated_at)
VALUES
    ('40000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'dev/catalog/headphones-placeholder.webp', 'image/webp', 'Placeholder headphones image', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('40000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002', 'dev/catalog/lamp-placeholder.webp', 'image/webp', 'Placeholder smart lamp image', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;
