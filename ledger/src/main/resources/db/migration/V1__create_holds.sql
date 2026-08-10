CREATE TABLE holds (
    id                UUID PRIMARY KEY,
    merchant_id       VARCHAR(64) NOT NULL,
    merchant_txn_ref  VARCHAR(128) NOT NULL,
    token             VARCHAR(64) NOT NULL,
    amount            NUMERIC(19,2) NOT NULL,
    currency          VARCHAR(3) NOT NULL,
    status            VARCHAR(16) NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    released_at       TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uq_holds_merchant_txn UNIQUE (merchant_id, merchant_txn_ref)
);

CREATE INDEX idx_holds_merchant_txn ON holds (merchant_id, merchant_txn_ref);
