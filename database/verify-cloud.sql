-- Solo lectura. Ejecutar sobre la base cloud para documentar tablas y columnas.
SELECT tablename FROM pg_tables WHERE schemaname = 'public' ORDER BY tablename;
SELECT table_name, column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name IN ('note','study_ai_analysis','course_progress')
ORDER BY table_name, ordinal_position;
SELECT name FROM roles ORDER BY name;
-- Consulta agregada, sin correos, contraseñas ni transcripciones.
SELECT status, count(*) AS total FROM study_ai_analysis GROUP BY status ORDER BY status;
