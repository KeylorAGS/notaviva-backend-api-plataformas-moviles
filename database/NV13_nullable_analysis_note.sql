-- Ejecutar UNA VEZ en la base correcta de desarrollo y en Neon ANTES del despliegue.
-- Cambio aditivo de nulabilidad: conserva datos y no borra tablas.
BEGIN;
ALTER TABLE study_ai_analysis ALTER COLUMN note_id DROP NOT NULL;
COMMIT;
-- Verificación: is_nullable debe ser YES.
SELECT is_nullable FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'study_ai_analysis' AND column_name = 'note_id';
