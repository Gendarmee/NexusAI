CREATE TABLE models (
    id                          VARCHAR(200) PRIMARY KEY,
    name                        VARCHAR(200) NOT NULL,
    description                 TEXT,
    provider                    VARCHAR(32)  NOT NULL,
    upstream_model              VARCHAR(200) NOT NULL,
    capabilities                VARCHAR(100) NOT NULL,
    context_length              INTEGER      NOT NULL DEFAULT 0,
    multiplier                  DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    free                        BOOLEAN      NOT NULL DEFAULT FALSE,
    enabled                     BOOLEAN      NOT NULL DEFAULT TRUE,
    input_price_per_million     DOUBLE PRECISION NOT NULL DEFAULT 0,
    output_price_per_million    DOUBLE PRECISION NOT NULL DEFAULT 0,
    sort_order                  INTEGER      NOT NULL DEFAULT 0,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE conversations (
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL,
    title       VARCHAR(200) NOT NULL,
    model       VARCHAR(200) NOT NULL,
    archived    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_conversations_user_updated ON conversations (user_id, updated_at DESC);

CREATE TABLE messages (
    id                  UUID PRIMARY KEY,
    conversation_id     UUID         NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    user_id             UUID         NOT NULL,
    role                VARCHAR(20)  NOT NULL,
    content             TEXT         NOT NULL,
    model               VARCHAR(200),
    prompt_tokens       BIGINT       NOT NULL DEFAULT 0,
    completion_tokens   BIGINT       NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_messages_conversation_created ON messages (conversation_id, created_at);

CREATE TABLE request_logs (
    id                  UUID PRIMARY KEY,
    request_id          UUID         NOT NULL UNIQUE,
    user_id             UUID         NOT NULL,
    model               VARCHAR(200) NOT NULL,
    provider            VARCHAR(32)  NOT NULL,
    prompt_tokens       BIGINT       NOT NULL DEFAULT 0,
    completion_tokens   BIGINT       NOT NULL DEFAULT 0,
    charged_tokens      BIGINT       NOT NULL DEFAULT 0,
    latency_ms          BIGINT,
    status              VARCHAR(20)  NOT NULL,
    error_code          VARCHAR(80),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_request_logs_user_created ON request_logs (user_id, created_at DESC);
