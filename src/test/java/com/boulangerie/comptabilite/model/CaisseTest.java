package com.boulangerie.comptabilite.model;

import com.boulangerie.administration.model.Utilisateur;
import com.boulangerie.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaisseTest {

    @Test
    void ouvertureInitialiseUneCaisseActive() {
        Caisse caisse = Caisse.ouvrir(new Utilisateur(), new BigDecimal("50000"));

        assertThat(caisse.getStatut()).isEqualTo(StatutCaisse.OUVERTE);
        assertThat(caisse.getSoldeInitial()).isEqualByComparingTo("50000");
    }

    @Test
    void ouvertureRejetteUnSoldeNegatifOuNul() {
        assertThatThrownBy(() -> Caisse.ouvrir(new Utilisateur(), new BigDecimal("-1")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> Caisse.ouvrir(new Utilisateur(), null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void soldeTheoriquePrendEnCompteInitialEntreesEtSorties() {
        Caisse caisse = Caisse.ouvrir(new Utilisateur(), new BigDecimal("10000"));

        assertThat(caisse.calculerSoldeTheorique(
                new BigDecimal("7500"), new BigDecimal("2500")))
                .isEqualByComparingTo("15000");
    }

    @Test
    void fermetureCalculeLEcartEtExigeUnMotif() {
        Caisse caisse = Caisse.ouvrir(new Utilisateur(), new BigDecimal("10000"));

        caisse.fermer(new BigDecimal("15000"), new BigDecimal("14500"), "Erreur de comptage", new Utilisateur());

        assertThat(caisse.getStatut()).isEqualTo(StatutCaisse.FERMEE);
        assertThat(caisse.getEcart()).isEqualByComparingTo("-500");
    }

    @Test
    void fermetureRejetteUnMotifAbsentQuandIlExisteUnEcart() {
        Caisse caisse = Caisse.ouvrir(new Utilisateur(), new BigDecimal("10000"));

        assertThatThrownBy(() ->
                caisse.fermer(new BigDecimal("15000"), new BigDecimal("14500"), " ", new Utilisateur()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void fermetureAvecSoldeConformeRetablitLeStatutFerme() {
        Caisse caisse = Caisse.ouvrir(new Utilisateur(), new BigDecimal("10000"));

        caisse.fermer(new BigDecimal("15000"), new BigDecimal("15000"), null, new Utilisateur());

        assertThat(caisse.getStatut()).isEqualTo(StatutCaisse.FERMEE);
        assertThat(caisse.getEcart()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThatThrownBy(caisse::verifierOuverte)
                .isInstanceOf(com.boulangerie.comptabilite.exception.CaisseFermeeException.class);
    }
}
