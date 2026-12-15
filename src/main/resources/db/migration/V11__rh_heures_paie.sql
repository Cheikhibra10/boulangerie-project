-- Heures de travail, majorations et jours fériés (module RH)

-- 1) Départ le lendemain (équipe NUIT : arrivée le soir, départ au matin)
ALTER TABLE presences
    ADD COLUMN IF NOT EXISTS depart_lendemain BOOLEAN NOT NULL DEFAULT FALSE;

-- 2) Jours fériés (les fêtes religieuses mobiles sont confirmées tardivement : donnée, pas code)
CREATE TABLE IF NOT EXISTS jours_feries (
                                            jour    DATE         PRIMARY KEY,
                                            libelle VARCHAR(120) NOT NULL
);

-- 3) Bulletin explicable : minutes et montants par catégorie
ALTER TABLE bulletins_paie
    ADD COLUMN IF NOT EXISTS primes                NUMERIC(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_travaillees   INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_hs15          INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_hs40          INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_nuit          INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_dimanche_jour INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS minutes_special       INTEGER        NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS montant_hs15          NUMERIC(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS montant_hs40          NUMERIC(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS montant_nuit          NUMERIC(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS montant_dimanche_jour NUMERIC(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS montant_special       NUMERIC(15, 2) NOT NULL DEFAULT 0;

COMMENT ON COLUMN bulletins_paie.primes IS 'Heures supplémentaires (payées en entier) + majorations nuit/dimanche/férié, incluses dans salaire_brut';