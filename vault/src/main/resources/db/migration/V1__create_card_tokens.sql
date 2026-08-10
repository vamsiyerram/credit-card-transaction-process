CREATE TABLE card_tokens (
    id              UUID PRIMARY KEY,
    token           VARCHAR(64) NOT NULL UNIQUE,
    pan_last4       VARCHAR(4) NOT NULL,
    pan_ciphertext  BYTEA NOT NULL,
    pan_iv          BYTEA NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX idx_card_tokens_token ON card_tokens (token);
