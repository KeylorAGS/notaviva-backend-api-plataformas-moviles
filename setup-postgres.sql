-- Ejecutar como superusuario (ej: psql -U postgres)

CREATE DATABASE notaviva;
CREATE USER notaviva WITH PASSWORD 'notaviva';
GRANT ALL PRIVILEGES ON DATABASE notaviva TO notaviva;

-- En PostgreSQL 15+, ademas hace falta este permiso extra sobre el
-- schema "public" (si no, Hibernate no puede crear tablas):
\c notaviva
GRANT ALL ON SCHEMA public TO notaviva;
