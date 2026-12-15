-- État partagé entre instances : notifications persistées et compteurs de tentatives de connexion.
-- Remplace les structures en mémoire (perdues au redémarrage, propres à chaque instance).

-- 1) Notifications
CREATE TABLE IF NOT EXISTS notifications (
    id         VARCHAR(36)   PRIMARY KEY,
    seq        BIGSERIAL     NOT NULL UNIQUE,      -- curseur monotone pour la diffusion entre instances
    type       VARCHAR(80)   NOT NULL,
    message    VARCHAR(1000) NOT NULL,
    montant    NUMERIC(15, 2),
    created_at TIMESTAMPTZ   NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_notifications_created_at ON notifications (created_at);

-- Rôles autorisés à voir chaque notification
CREATE TABLE IF NOT EXISTS notification_audience (
    notification_id VARCHAR(36) NOT NULL REFERENCES notifications (id) ON DELETE CASCADE,
    role            VARCHAR(50) NOT NULL,
    PRIMARY KEY (notification_id, role)
);

CREATE INDEX IF NOT EXISTS idx_notification_audience_role ON notification_audience (role);

-- État « lu » par utilisateur (claim sub du jeton)
CREATE TABLE IF NOT EXISTS notification_lectures (
    notification_id VARCHAR(36)  NOT NULL REFERENCES notifications (id) ON DELETE CASCADE,
    username        VARCHAR(100) NOT NULL,
    PRIMARY KEY (notification_id, username)
);

-- 2) Limitation des tentatives de connexion (clés hachées : aucun email ni IP en clair)
CREATE TABLE IF NOT EXISTS login_attempts (
    cle           VARCHAR(80) PRIMARY KEY,
    fenetre_debut TIMESTAMPTZ NOT NULL,
    tentatives    INTEGER     NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_login_attempts_fenetre ON login_attempts (fenetre_debut);

COMMENT ON COLUMN notifications.seq IS 'Curseur croissant : chaque instance relaie par WebSocket les notifications créées par les autres';
COMMENT ON TABLE login_attempts IS 'Compteurs de tentatives échouées par fenêtre glissante ; clés = SHA-256 (email ou IP)';
