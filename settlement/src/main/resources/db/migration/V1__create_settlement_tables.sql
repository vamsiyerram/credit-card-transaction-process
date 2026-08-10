CREATE TABLE settlement_batches (
    id                UUID PRIMARY KEY,
    cutoff_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    transaction_count INTEGER NOT NULL,
    total_amount      NUMERIC(19,2) NOT NULL,
    file_path         VARCHAR(256) NOT NULL,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE captured_transactions (
    id                UUID PRIMARY KEY,
    event_id          VARCHAR(64) NOT NULL UNIQUE,
    merchant_id       VARCHAR(64) NOT NULL,
    merchant_txn_ref  VARCHAR(128) NOT NULL,
    hold_id           VARCHAR(64) NOT NULL,
    amount            NUMERIC(19,2) NOT NULL,
    currency          VARCHAR(3) NOT NULL,
    captured_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    status            VARCHAR(24) NOT NULL,
    batch_id          UUID REFERENCES settlement_batches (id),
    settled_at        TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uq_captured_merchant_txn UNIQUE (merchant_id, merchant_txn_ref)
);

CREATE INDEX idx_captured_status ON captured_transactions (status);
