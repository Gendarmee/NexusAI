CREATE TABLE payments (
    id                      UUID PRIMARY KEY,
    user_id                 UUID         NOT NULL,
    plan_code               VARCHAR(32)  NOT NULL,
    provider                VARCHAR(20)  NOT NULL,
    status                  VARCHAR(20)  NOT NULL,
    amount_cents            BIGINT       NOT NULL,
    currency                VARCHAR(3)   NOT NULL,
    provider_session_id     VARCHAR(255),
    provider_payment_id     VARCHAR(255),
    checkout_url            VARCHAR(2048),
    idempotency_key         VARCHAR(120) NOT NULL UNIQUE,
    metadata                TEXT,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at            TIMESTAMPTZ
);

CREATE INDEX ix_payments_user_created ON payments (user_id, created_at DESC);
CREATE INDEX ix_payments_session ON payments (provider_session_id);

CREATE TABLE payment_events (
    id              UUID PRIMARY KEY,
    payment_id      UUID         NOT NULL REFERENCES payments (id) ON DELETE CASCADE,
    event_id        VARCHAR(120) NOT NULL UNIQUE,
    event_type      VARCHAR(80)  NOT NULL,
    payload         TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_payment_events_payment ON payment_events (payment_id);

CREATE TABLE outbox_events (
    id              UUID PRIMARY KEY,
    aggregate_type  VARCHAR(40)  NOT NULL,
    aggregate_id    UUID         NOT NULL,
    event_type      VARCHAR(60)  NOT NULL,
    payload         TEXT         NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    attempts        INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at         TIMESTAMPTZ
);

CREATE INDEX ix_outbox_status_created ON outbox_events (status, created_at);
