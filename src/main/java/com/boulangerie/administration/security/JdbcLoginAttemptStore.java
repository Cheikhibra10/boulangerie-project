package com.boulangerie.administration.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Compteurs en PostgreSQL (table {@code login_attempts}). L'incrément est <b>atomique</b> (une seule instruction
 * {@code INSERT ... ON CONFLICT DO UPDATE}) : deux instances qui comptent en même temps ne perdent aucune tentative.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "boulangerie.state.store", havingValue = "database", matchIfMissing = true)
class JdbcLoginAttemptStore implements LoginAttemptStore {

    private static final String INCREMENTER = """
            INSERT INTO login_attempts (cle, fenetre_debut, tentatives)
            VALUES (?, now(), 1)
            ON CONFLICT (cle) DO UPDATE SET
                tentatives = CASE WHEN login_attempts.fenetre_debut <= now() - make_interval(secs => ?::double precision)
                                  THEN 1 ELSE login_attempts.tentatives + 1 END,
                fenetre_debut = CASE WHEN login_attempts.fenetre_debut <= now() - make_interval(secs => ?::double precision)
                                     THEN now() ELSE login_attempts.fenetre_debut END
            RETURNING tentatives
            """;

    private static final String COMPTER = """
            SELECT tentatives FROM login_attempts
            WHERE cle = ? AND fenetre_debut > now() - make_interval(secs => ?::double precision)
            """;

    private static final String EFFACER = "DELETE FROM login_attempts WHERE cle = ?";

    private static final String PURGER = """
            DELETE FROM login_attempts
            WHERE fenetre_debut < now() - make_interval(secs => ?::double precision)
            """;

    private final JdbcTemplate jdbc;

    @Override
    public int incrementer(String cle, Duration fenetre) {
        double secondes = fenetre.toSeconds();
        Integer tentatives = jdbc.queryForObject(INCREMENTER, Integer.class, cle, secondes, secondes);
        return tentatives == null ? 1 : tentatives;
    }

    @Override
    public int compter(String cle, Duration fenetre) {
        List<Integer> resultat = jdbc.queryForList(COMPTER, Integer.class, cle, (double) fenetre.toSeconds());
        return resultat.isEmpty() ? 0 : resultat.get(0);
    }

    @Override
    public void effacer(String cle) {
        jdbc.update(EFFACER, cle);
    }

    @Override
    public int purger(Duration conservation) {
        return jdbc.update(PURGER, (double) conservation.toSeconds());
    }
}
