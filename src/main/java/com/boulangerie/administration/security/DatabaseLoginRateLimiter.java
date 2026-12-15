package com.boulangerie.administration.security;

import com.boulangerie.shared.exception.RateLimitExceededException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Limiteur de connexion à compteurs partagés (base de données) : mêmes règles qu'avant (5 échecs par compte,
 * 20 par adresse IP, fenêtre de 15 minutes) mais valables pour toutes les instances et conservées au redémarrage.
 * <p>
 * Les clés sont des empreintes SHA-256 : ni l'email ni l'adresse IP ne sont stockés en clair.
 * Si la base de compteurs est indisponible, la vérification est <b>laissée passante</b> (et l'erreur journalisée) :
 * la connexion reste protégée par Keycloak.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "boulangerie.state.store", havingValue = "database", matchIfMissing = true)
public class DatabaseLoginRateLimiter implements LoginRateLimiter {

    static final int MAX_TENTATIVES_PAR_EMAIL = 5;
    static final int MAX_TENTATIVES_PAR_IP = 20;
    static final Duration FENETRE = Duration.ofMinutes(15);
    static final Duration CONSERVATION = Duration.ofHours(24);

    private final LoginAttemptStore store;

    @Override
    public void checkAllowed(String email, String clientIp) {
        try {
            if (store.compter(cleEmail(email), FENETRE) >= MAX_TENTATIVES_PAR_EMAIL) {
                throw new RateLimitExceededException(
                        "Trop de tentatives de connexion pour ce compte. Réessayez dans 15 minutes.");
            }
            if (store.compter(cleIp(clientIp), FENETRE) >= MAX_TENTATIVES_PAR_IP) {
                throw new RateLimitExceededException(
                        "Trop de tentatives depuis cette adresse IP. Réessayez dans 15 minutes.");
            }
        } catch (DataAccessException e) {
            log.error("Compteurs de connexion indisponibles : vérification ignorée", e);
        }
    }

    @Override
    public void recordFailure(String email, String clientIp) {
        try {
            store.incrementer(cleEmail(email), FENETRE);
            store.incrementer(cleIp(clientIp), FENETRE);
        } catch (DataAccessException e) {
            log.error("Échec de connexion non comptabilisé (compteurs indisponibles)", e);
        }
    }

    @Override
    public void recordSuccess(String email, String clientIp) {
        try {
            store.effacer(cleEmail(email));   // le compteur de l'IP n'est pas remis à zéro (IP souvent partagée)
        } catch (DataAccessException e) {
            log.error("Compteur de connexion non remis à zéro", e);
        }
    }

    /** Ménage horaire : supprime les compteurs expirés depuis plus de 24 h. Idempotent, sans verrou. */
    @Scheduled(fixedDelayString = "${boulangerie.login.purge-interval-ms:3600000}")
    public void purger() {
        try {
            int supprimes = store.purger(CONSERVATION);
            if (supprimes > 0) {
                log.debug("{} compteur(s) de connexion expiré(s) supprimé(s)", supprimes);
            }
        } catch (DataAccessException e) {
            log.warn("Purge des compteurs de connexion impossible : {}", e.getMessage());
        }
    }

    static String cleEmail(String email) {
        return "email:" + empreinte(email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }

    static String cleIp(String clientIp) {
        return "ip:" + empreinte(clientIp == null ? "unknown" : clientIp);
    }

    private static String empreinte(String valeur) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(valeur.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
