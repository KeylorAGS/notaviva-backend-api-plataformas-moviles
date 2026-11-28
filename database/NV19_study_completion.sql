BEGIN;
CREATE TABLE IF NOT EXISTS study_draft (
 id varchar(36) PRIMARY KEY, owner_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE, course_id bigint NOT NULL REFERENCES courses(id) ON DELETE CASCADE,
 title varchar(120) NOT NULL, pages_json text NOT NULL, created_at timestamptz NOT NULL DEFAULT now(),
 analysis_id bigint REFERENCES study_ai_analysis(id));
CREATE INDEX IF NOT EXISTS idx_draft_owner ON study_draft(owner_id,course_id,created_at DESC);
CREATE TABLE IF NOT EXISTS study_draft_image (
 draft_id varchar(36) NOT NULL REFERENCES study_draft(id) ON DELETE CASCADE,
 page_number integer NOT NULL, mime_type varchar(30) NOT NULL, image_data bytea NOT NULL,
 PRIMARY KEY(draft_id,page_number));
CREATE TABLE IF NOT EXISTS study_attempt (
 id varchar(36) PRIMARY KEY, owner_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE, analysis_id bigint NOT NULL REFERENCES study_ai_analysis(id),
 topic_id bigint NOT NULL REFERENCES topic(id), quiz_id bigint NOT NULL REFERENCES quiz(id),
 questions_json text NOT NULL, answers_json text NOT NULL DEFAULT '[]',
 result_id bigint REFERENCES quiz_result(id), created_at timestamptz NOT NULL DEFAULT now());
CREATE INDEX IF NOT EXISTS idx_attempt_owner ON study_attempt(owner_id,created_at DESC);
CREATE TABLE IF NOT EXISTS study_ai_budget (
 owner_id bigint PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE, quota_day date NOT NULL DEFAULT current_date,
 calls integer NOT NULL DEFAULT 0, lease_until timestamptz NOT NULL DEFAULT now(), lease_key varchar(36));
COMMIT;
