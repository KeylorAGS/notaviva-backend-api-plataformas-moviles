-- Opcional: limpia únicamente borradores FAILED VACÍOS heredados de NV-07/10.
-- Ejecutar con la API detenida, después de NV13_nullable_analysis_note.sql.
-- Mantiene las filas de análisis FAILED para auditoría y no toca apuntes completados.
BEGIN;
CREATE TEMP TABLE nv13_empty_notes ON COMMIT DROP AS
SELECT n.id FROM note n JOIN study_ai_analysis a ON a.note_id = n.id
WHERE a.status = 'FAILED' AND n.content = ''
AND n.images_json::jsonb = '[]'::jsonb AND n.gaps_json::jsonb = '[]'::jsonb;
UPDATE study_ai_analysis SET note_id = NULL, version = version + 1
WHERE status = 'FAILED' AND note_id IN (SELECT id FROM nv13_empty_notes);
DELETE FROM note n WHERE n.id IN (SELECT id FROM nv13_empty_notes)
AND NOT EXISTS (SELECT 1 FROM study_ai_analysis a WHERE a.note_id = n.id);
COMMIT;
