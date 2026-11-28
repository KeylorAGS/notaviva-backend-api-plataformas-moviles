-- Ejecutar conectado a notaviva_lab6 después de iniciar Spring con NV-03.
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'public' AND table_name IN
('users','roles','privileges','user_role','role_privilege','courses','course_user',
 'course_progress','topic','note','quiz','quiz_result','notification')
ORDER BY table_name;
-- Resultado esperado: 13 filas (las 8 existentes y las 5 nuevas).
SELECT table_name, column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND column_name IN
('flashcards_json','images_json','gaps_json','questions_json')
ORDER BY table_name, column_name;
-- Resultado esperado: las 4 columnas de tipo json, no varchar.
SELECT tc.table_name, kcu.column_name, ccu.table_name AS referenced_table
FROM information_schema.table_constraints tc
JOIN information_schema.key_column_usage kcu ON tc.constraint_name = kcu.constraint_name
 AND tc.constraint_schema = kcu.constraint_schema
JOIN information_schema.constraint_column_usage ccu ON tc.constraint_name = ccu.constraint_name
 AND tc.constraint_schema = ccu.constraint_schema
WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
 AND tc.table_name IN ('topic','note','quiz','quiz_result','notification')
ORDER BY tc.table_name, kcu.column_name;
-- Resultado esperado: 7 relaciones FK de las entidades nuevas.
