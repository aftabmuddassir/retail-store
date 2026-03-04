INSERT INTO inventory (product_id, product_name, available_quantity)
VALUES
    ('PROD001', 'iPhone 15', 5),
    ('PROD002', 'Samsung TV', 0),
    ('PROD003', 'Nike Shoes', 20),
    ('PROD004', 'PlayStation 5', 2)
ON CONFLICT (product_id) DO NOTHING;
