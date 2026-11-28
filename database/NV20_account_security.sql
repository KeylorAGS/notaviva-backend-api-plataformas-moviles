BEGIN;
ALTER TABLE users ADD COLUMN IF NOT EXISTS credentials_version bigint NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified boolean NOT NULL DEFAULT false;
CREATE TABLE IF NOT EXISTS account_challenge (
 id varchar(36) PRIMARY KEY, user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 token_hash varchar(64) NOT NULL UNIQUE, purpose varchar(10) NOT NULL,
 expires_at timestamptz NOT NULL, consumed boolean NOT NULL DEFAULT false,
 dispatched boolean NOT NULL DEFAULT false, created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX IF NOT EXISTS idx_challenge_expiry ON account_challenge(expires_at);
CREATE TABLE IF NOT EXISTS account_mail_limit (bucket varchar(80) PRIMARY KEY, window_start timestamptz NOT NULL, amount integer NOT NULL);
COMMIT;
