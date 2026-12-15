package com.boulangerie.notifications;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationAudienceTest {

    @Test
    void salesAndCashNotifications_areVisibleToTheCashier() {
        for (String type : new String[] {"VentePayee", "VenteAnnulee", "VenteRetournee", "MouvementCaisse"}) {
            assertThat(NotificationAudience.rolesFor(type)).as(type)
                    .containsExactlyInAnyOrder("ADMIN", "MANAGER", "CAISSIER");
        }
    }

    @Test
    void stockAlerts_areVisibleToProduction_butNotToTheCashier() {
        assertThat(NotificationAudience.rolesFor("StockSeuilAtteint"))
                .containsExactlyInAnyOrder("ADMIN", "MANAGER", "GESTIONNAIRE_PRODUCTION");
    }

    @Test
    void financialAndHrNotifications_areManagementOnly() {
        for (String type : new String[] {"DepenseEnregistree", "AchatReceptionne", "CompteRenduLivreurCloture",
                "VersementAbonnementEnregistre", "PaiementAbonnementEnregistre", "PeriodeAutomatique", "UtilisateurCree"}) {
            assertThat(NotificationAudience.rolesFor(type)).as(type).containsExactlyInAnyOrder("ADMIN", "MANAGER");
        }
    }

    @Test
    void unknownType_defaultsToTheMostRestrictiveAudience() {
        assertThat(NotificationAudience.rolesFor("NouvelEvenement")).containsExactlyInAnyOrder("ADMIN", "MANAGER");
    }
}
