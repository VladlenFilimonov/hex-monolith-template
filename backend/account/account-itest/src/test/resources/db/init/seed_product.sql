INSERT INTO product (product_id, name, owner_account_id, created_at)
VALUES (?, ?, ?, NOW()) ON CONFLICT (product_id) DO NOTHING
