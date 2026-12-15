package com.boulangerie.notifications;

import java.util.Map;
import java.util.Set;

/**
 * Qui a le droit de voir quel type de notification. Un seul endroit à modifier.
 * Un type inconnu (nouvel événement) n'est visible que des administrateurs et des managers.
 */
public final class NotificationAudience {

    public static final String ADMIN = "ADMIN";
    public static final String MANAGER = "MANAGER";
    public static final String CAISSIER = "CAISSIER";
    public static final String GESTIONNAIRE_PRODUCTION = "GESTIONNAIRE_PRODUCTION";

    private static final Set<String> PAR_DEFAUT = Set.of(ADMIN, MANAGER);
    private static final Set<String> CAISSE = Set.of(ADMIN, MANAGER, CAISSIER);
    private static final Set<String> PRODUCTION = Set.of(ADMIN, MANAGER, GESTIONNAIRE_PRODUCTION);

    private static final Map<String, Set<String>> PAR_TYPE = Map.of(
            "VentePayee", CAISSE,
            "VenteAnnulee", CAISSE,
            "VenteRetournee", CAISSE,
            "MouvementCaisse", CAISSE,
            "StockSeuilAtteint", PRODUCTION
    );

    private NotificationAudience() {
    }

    public static Set<String> rolesFor(String type) {
        return PAR_TYPE.getOrDefault(type, PAR_DEFAUT);
    }
}
