CREATE TABLE user_profiles (
    id              UUID PRIMARY KEY,
    email           VARCHAR(320) NOT NULL,
    display_name    VARCHAR(120) NOT NULL,
    avatar_url      VARCHAR(512),
    locale          VARCHAR(16)  NOT NULL DEFAULT 'ru',
    timezone        VARCHAR(64)  NOT NULL DEFAULT 'Europe/Moscow',
    roles           VARCHAR(255) NOT NULL DEFAULT 'USER',
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    provisioned     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_seen_at    TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_user_profiles_email ON user_profiles (lower(email));
CREATE INDEX ix_user_profiles_provisioned ON user_profiles (provisioned) WHERE provisioned = FALSE;

CREATE TABLE api_keys (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES user_profiles (id) ON DELETE CASCADE,
    name            VARCHAR(80)  NOT NULL,
    prefix          VARCHAR(16)  NOT NULL,
    key_hash        VARCHAR(128) NOT NULL,
    last4           VARCHAR(4)   NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_used_at    TIMESTAMPTZ,
    revoked_at      TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ
);

CREATE INDEX ix_api_keys_prefix ON api_keys (prefix);
CREATE INDEX ix_api_keys_user_id ON api_keys (user_id);
