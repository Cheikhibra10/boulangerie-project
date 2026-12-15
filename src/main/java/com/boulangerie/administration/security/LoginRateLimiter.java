package com.boulangerie.administration.security;

/**
 * Limitation des tentatives de connexion : au plus 5 échecs par compte et 20 par adresse IP sur 15 minutes.
 * <p>
 * L'implémentation par défaut ({@link DatabaseLoginRateLimiter}) garde les compteurs en base : ils sont partagés par
 * toutes les instances et survivent aux redémarrages. {@link InMemoryLoginRateLimiter} sert aux tests.
 */
public interface LoginRateLimiter {

    /** @throws com.boulangerie.shared.exception.RateLimitExceededException si le compte ou l'adresse IP est bloqué */
    void checkAllowed(String email, String clientIp);

    void recordFailure(String email, String clientIp);

    /** Une connexion réussie remet à zéro le compteur du compte (pas celui de l'adresse IP, souvent partagée). */
    void recordSuccess(String email, String clientIp);
}
