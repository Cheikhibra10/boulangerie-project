-- Vxx__contrat_equipe_jour_repos.sql
ALTER TABLE contrats
    ADD COLUMN IF NOT EXISTS equipe VARCHAR(20),
    ADD COLUMN IF NOT EXISTS jour_repos INTEGER;

CREATE INDEX IF NOT EXISTS idx_contrat_equipe ON contrats (equipe);

COMMENT ON COLUMN contrats.equipe IS 'MATIN | SOIR | NUIT';
COMMENT ON COLUMN contrats.jour_repos IS '1=Lundi … 7=Dimanche (JOURNALIER)';