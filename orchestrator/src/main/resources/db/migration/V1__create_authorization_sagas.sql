CREATE TABLE authorization_sagas (
    id                UUID PRIMARY KEY,
    merchant_id       VARCHAR(64) NOT NULL,
    merchant_txn_ref  VARCHAR(128) NOT NULL,
    amount            NUMERIC(19,2) NOT NULL,
    currency          VARCHAR(3) NOT NULL,
    status            VARCHAR(24) NOT NULL,
    token             VARCHAR(64),
    fraud_decision    VARCHAR(16),
    risk_score        INTEGER,
    hold_id           VARCHAR(64),
    stan              VARCHAR(12),
    rrn               VARCHAR(16),
    auth_code         VARCHAR(16),
    decline_reason    VARCHAR(64),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),

    CONSTRAINT uq_saga_merchant_txn UNIQUE (merchant_id, merchant_txn_ref)
);

CREATE INDEX idx_saga_merchant_txn ON authorization_sagas (merchant_id, merchant_txn_ref);
CREATE INDEX idx_saga_status_updated ON authorization_sagas (status, updated_at);
