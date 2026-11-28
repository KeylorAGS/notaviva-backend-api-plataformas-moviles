-- Ejecutar en pgAdmin conectado como postgres a la BD postgres, con autocommit.
-- Reutiliza el rol local notaviva del proyecto; si no existe, créelo desde pgAdmin
-- (Login/Group Roles) con Login y una contraseña privada antes de ejecutar esto.
-- No ejecutar si las bases ya existen. No borra ni cambia la BD notaviva original.
CREATE DATABASE notaviva_lab6 OWNER notaviva;
CREATE DATABASE notaviva_lab6_test OWNER notaviva;
