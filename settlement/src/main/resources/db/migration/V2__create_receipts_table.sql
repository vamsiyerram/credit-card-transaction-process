CREATE TABLE receipts (
    id                UUID PRIMARY KEY,
    transaction_id    UUID NOT NULL REFERENCES captured_transactions (id),
    merchant_id       VARCHAR(64) NOT NULL,
    merchant_txn_ref  VARCHAR(128) NOT NULL,
    batch_id          UUID NOT NULL REFERENCES settlement_batches (id),
    s3_bucket         VARCHAR(128) NOT NULL,
    s3_key            VARCHAR(512) NOT NULL,
    status            VARCHAR(16) NOT NULL,
    error_message     VARCHAR(1024),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    uploaded_at       TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uq_receipt_transaction UNIQUE (transaction_id)
);

CREATE INDEX idx_receipts_merchant_txn ON receipts (merchant_id, merchant_txn_ref);
