CREATE SEQUENCE account_db_id_seq;

CREATE TABLE account
(
    db_id        BIGINT PRIMARY KEY   DEFAULT nextval('account_db_id_seq'),
    account_id   TEXT        NOT NULL UNIQUE,
    display_name TEXT        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX account_created_at_idx ON account (created_at DESC);

ALTER SEQUENCE account_db_id_seq OWNED BY account.db_id;
