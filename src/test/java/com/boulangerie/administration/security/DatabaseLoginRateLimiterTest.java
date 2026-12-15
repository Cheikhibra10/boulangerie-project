package com.boulangerie.administration.security;

import com.boulangerie.shared.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseLoginRateLimiterTest {

    /** Compteurs en mémoire, sans notion de fenêtre : suffisant pour tester la politique. */
    static class FakeStore implements LoginAttemptStore {
        final Map<String, Integer> compteurs = new HashMap<>();
        Duration derniereFenetre;
        boolean enPanne;

        @Override
        public int incrementer(String cle, Duration fenetre) {
            panne();
            derniereFenetre = fenetre;
            return compteurs.merge(cle, 1, Integer::sum);
        }

        @Override
        public int compter(String cle, Duration fenetre) {
            panne();
            derniereFenetre = fenetre;
            return compteurs.getOrDefault(cle, 0);
        }

        @Override
        public void effacer(String cle) {
            panne();
            compteurs.remove(cle);
        }

        @Override
        public int purger(Duration conservation) {
            panne();
            return 0;
        }

        private void panne() {
            if (enPanne) {
                throw new QueryTimeoutException("base indisponible");
            }
        }
    }

    private FakeStore store;
    private DatabaseLoginRateLimiter limiter;

    @BeforeEach
    void setUp() {
        store = new FakeStore();
        limiter = new DatabaseLoginRateLimiter(store);
    }

    private void echecs(String email, String ip, int n) {
        for (int i = 0; i < n; i++) {
            limiter.recordFailure(email, ip);
        }
    }

    @Test
    void accountIsBlockedAfterFiveFailures() {
        echecs("awa@boulangerie.sn", "10.0.0.1", 4);
        assertThatCode(() -> limiter.checkAllowed("awa@boulangerie.sn", "10.0.0.1")).doesNotThrowAnyException();

        limiter.recordFailure("awa@boulangerie.sn", "10.0.0.1");

        assertThatThrownBy(() -> limiter.checkAllowed("awa@boulangerie.sn", "10.0.0.1"))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("compte");
    }

    @Test
    void ipIsBlockedAfterTwentyFailuresAcrossAccounts() {
        for (int i = 0; i < 20; i++) {
            limiter.recordFailure("user" + i + "@x.sn", "10.0.0.9");   // un compte différent à chaque fois
        }

        assertThatThrownBy(() -> limiter.checkAllowed("nouveau@x.sn", "10.0.0.9"))
                .isInstanceOf(RateLimitExceededException.class)
                .hasMessageContaining("adresse IP");
        assertThatCode(() -> limiter.checkAllowed("nouveau@x.sn", "10.0.0.10")).doesNotThrowAnyException();
    }

    @Test
    void emailIsCaseAndSpaceInsensitive() {
        echecs("Awa@Boulangerie.sn", "1.1.1.1", 3);
        echecs("  awa@boulangerie.sn ", "1.1.1.2", 2);

        assertThatThrownBy(() -> limiter.checkAllowed("AWA@BOULANGERIE.SN", "1.1.1.3"))
                .isInstanceOf(RateLimitExceededException.class);
    }

    @Test
    void aSuccessfulLoginResetsTheAccountButNotTheIp() {
        echecs("awa@boulangerie.sn", "10.0.0.1", 4);

        limiter.recordSuccess("awa@boulangerie.sn", "10.0.0.1");

        assertThat(store.compter(DatabaseLoginRateLimiter.cleEmail("awa@boulangerie.sn"), Duration.ZERO)).isZero();
        assertThat(store.compter(DatabaseLoginRateLimiter.cleIp("10.0.0.1"), Duration.ZERO)).isEqualTo(4);
    }

    @Test
    void windowIsFifteenMinutes() {
        limiter.recordFailure("awa@boulangerie.sn", "10.0.0.1");

        assertThat(store.derniereFenetre).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void keysNeverContainTheEmailOrTheIpInClear() {
        limiter.recordFailure("awa@boulangerie.sn", "10.0.0.1");

        assertThat(store.compteurs.keySet()).allSatisfy(cle -> {
            assertThat(cle).doesNotContain("awa").doesNotContain("@").doesNotContain("10.0.0.1");
            assertThat(cle).matches("(email|ip):[0-9a-f]{64}");
        });
        assertThat(DatabaseLoginRateLimiter.cleEmail("a@b.sn")).hasSizeLessThanOrEqualTo(80);   // colonne VARCHAR(80)
    }

    @Test
    void missingValuesDoNotCrash() {
        assertThatCode(() -> {
            limiter.checkAllowed(null, null);
            limiter.recordFailure(null, null);
            limiter.recordSuccess(null, null);
        }).doesNotThrowAnyException();
    }

    @Test
    void ifTheCounterStoreIsDown_loginIsNotBlocked() {
        store.enPanne = true;

        assertThatCode(() -> {
            limiter.checkAllowed("awa@boulangerie.sn", "10.0.0.1");
            limiter.recordFailure("awa@boulangerie.sn", "10.0.0.1");
            limiter.recordSuccess("awa@boulangerie.sn", "10.0.0.1");
            limiter.purger();
        }).doesNotThrowAnyException();
    }
}
