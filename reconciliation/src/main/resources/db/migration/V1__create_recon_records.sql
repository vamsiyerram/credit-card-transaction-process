CREATE TABLE recon_records (
    id                UUID PRIMARY KEY,
    merchant_id       VARCHAR(64) NOT NULL,
    merchant_txn_ref  VARCHAR(128) NOT NULL,
    captured_at       TIMESTAMP WITH TIME ZONE,
    settled_at        TIMESTAMP WITH TIME ZONE,
    batch_id          VARCHAR(64),
    status            VARCHAR(32) NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),

    CONSTRAINT uq_recon_merchant_txn UNIQUE (merchant_id, merchant_txn_ref)
);
