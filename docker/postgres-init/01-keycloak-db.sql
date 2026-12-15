-- Exécuté une seule fois, à la première initialisation du volume PostgreSQL.
-- Keycloak utilise sa propre base (voir KC_DB_URL dans docker-compose.yml).
CREATE DATABASE keycloak;
