BEGIN;
ALTER TABLE notification ADD COLUMN IF NOT EXISTS source_key varchar(100);
CREATE UNIQUE INDEX IF NOT EXISTS uk_notification_source ON notification(source_key);
CREATE INDEX IF NOT EXISTS idx_notification_user_date ON notification(user_id,date DESC);
COMMIT;
