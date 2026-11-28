-- NV22: códigos de 6 dígitos con límite de intentos. Aplicar en Neon ANTES de desplegar el backend.
BEGIN;
ALTER TABLE account_challenge ADD COLUMN IF NOT EXISTS attempts integer NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS idx_challenge_user_purpose ON account_challenge(user_id, purpose, created_at DESC);
COMMIT;
