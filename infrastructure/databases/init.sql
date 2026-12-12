-- Runs once on first Postgres start. The main database (nexus) is created by
-- POSTGRES_DB; Keycloak gets its own database.
CREATE DATABASE keycloak OWNER nexus;
