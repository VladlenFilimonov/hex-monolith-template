CREATE SEQUENCE product_db_id_seq;

CREATE TABLE product
(
    db_id            BIGINT PRIMARY KEY   DEFAULT nextval('product_db_id_seq'),
    product_id       TEXT        NOT NULL UNIQUE,
    name             TEXT        NOT NULL,
    owner_account_id TEXT        NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX product_created_at_idx ON product (created_at DESC);
CREATE INDEX product_owner_account_id_idx ON product (owner_account_id);

ALTER SEQUENCE product_db_id_seq OWNED BY product.db_id;
