CREATE TABLE plans (
    code            VARCHAR(32) PRIMARY KEY,
    name            VARCHAR(80)  NOT NULL,
    description     VARCHAR(500),
    price_cents     BIGINT       NOT NULL DEFAULT 0,
    currency        VARCHAR(3)   NOT NULL DEFAULT 'USD',
    tokens          BIGINT       NOT NULL,
    duration_days   INTEGER      NOT NULL DEFAULT 30,
    features        TEXT,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE subscriptions (
    id                          UUID PRIMARY KEY,
    user_id                     UUID         NOT NULL UNIQUE,
    plan_code                   VARCHAR(32)  NOT NULL REFERENCES plans (code),
    status                      VARCHAR(20)  NOT NULL,
    provider                    VARCHAR(32),
    provider_subscription_id    VARCHAR(255),
    current_period_start        TIMESTAMPTZ  NOT NULL,
    current_period_end          TIMESTAMPTZ  NOT NULL,
    cancel_at_period_end        BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_subscriptions_due ON subscriptions (current_period_end) WHERE status = 'ACTIVE';

CREATE TABLE token_accounts (
    id                  UUID PRIMARY KEY,
    user_id             UUID         NOT NULL UNIQUE,
    balance             BIGINT       NOT NULL DEFAULT 0,
    reserved            BIGINT       NOT NULL DEFAULT 0,
    lifetime_granted    BIGINT       NOT NULL DEFAULT 0,
    lifetime_spent      BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE reservations (
    id                  UUID PRIMARY KEY,
    request_id          UUID         NOT NULL UNIQUE,
    user_id             UUID         NOT NULL,
    model               VARCHAR(120),
    reserved_tokens     BIGINT       NOT NULL,
    charged_tokens      BIGINT       NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at          TIMESTAMPTZ  NOT NULL,
    settled_at          TIMESTAMPTZ
);

CREATE INDEX ix_reservations_expiry ON reservations (expires_at) WHERE status = 'RESERVED';
CREATE INDEX ix_reservations_user ON reservations (user_id, created_at DESC);

CREATE TABLE token_transactions (
    id                  UUID PRIMARY KEY,
    user_id             UUID         NOT NULL,
    type                VARCHAR(20)  NOT NULL,
    amount              BIGINT       NOT NULL,
    balance_after       BIGINT       NOT NULL,
    reason              VARCHAR(80)  NOT NULL,
    reference_id        VARCHAR(120) NOT NULL,
    metadata            TEXT,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_token_transactions_reference ON token_transactions (reference_id);
CREATE INDEX ix_token_transactions_user_created ON token_transactions (user_id, created_at DESC);

CREATE TABLE usage_records (
    id                  UUID PRIMARY KEY,
    request_id          UUID         NOT NULL UNIQUE,
    user_id             UUID         NOT NULL,
    model               VARCHAR(120) NOT NULL,
    prompt_tokens       BIGINT       NOT NULL,
    completion_tokens   BIGINT       NOT NULL,
    total_tokens        BIGINT       NOT NULL,
    charged_tokens      BIGINT       NOT NULL,
    latency_ms          BIGINT,
    status              VARCHAR(20)  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_usage_records_user_created ON usage_records (user_id, created_at DESC);

CREATE TABLE processed_events (
    event_id        UUID PRIMARY KEY,
    event_type      VARCHAR(60) NOT NULL,
    processed_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
