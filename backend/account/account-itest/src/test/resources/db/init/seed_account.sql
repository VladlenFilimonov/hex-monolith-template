INSERT INTO account (account_id, display_name, created_at)
VALUES (?, ?, NOW()) ON CONFLICT (account_id) DO NOTHING
