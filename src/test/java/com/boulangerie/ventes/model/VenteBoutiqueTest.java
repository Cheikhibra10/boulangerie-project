package com.boulangerie.ventes.model;

import com.boulangerie.shared.exception.BadRequestException;
import com.boulangerie.shared.model.TypePaiement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VenteBoutiqueTest {

    @Test
    void ajoutEtFinalisationCalculentLeTotal() {
        VenteBoutique vente = new VenteBoutique();
        LigneVenteBoutique ligne = new LigneVenteBoutique();
        ligne.initialiser(10L, "Pain", new BigDecimal("3"), new BigDecimal("500"));

        vente.ajouterLigne(ligne);
        vente.finaliser();

        assertThat(vente.getTotal()).isEqualByComparingTo("1500");
    }

    @Test
    void encaissementExigeLeMontantExact() {
        VenteBoutique vente = new VenteBoutique();
        LigneVenteBoutique ligne = new LigneVenteBoutique();
        ligne.initialiser(10L, "Pain", BigDecimal.ONE, new BigDecimal("500"));
        vente.ajouterLigne(ligne);
        vente.finaliser();

        Paiement mauvaisPaiement = new Paiement();
        mauvaisPaiement.setMontant(new BigDecimal("400"));
        mauvaisPaiement.setModePaiement(TypePaiement.CASH);

        assertThatThrownBy(() -> vente.encaisser(mauvaisPaiement))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void retourNePeutPasDepasserLaQuantiteVendue() {
        LigneVenteBoutique ligne = new LigneVenteBoutique();
        ligne.initialiser(10L, "Pain", new BigDecimal("2"), new BigDecimal("500"));

        ligne.retourner(BigDecimal.ONE);
        assertThat(ligne.getQuantiteRetournee()).isEqualByComparingTo("1");

        ligne.retourner(BigDecimal.ONE);
        assertThat(ligne.getQuantiteRetournee()).isEqualByComparingTo("2");
        assertThatThrownBy(() -> ligne.retourner(BigDecimal.ONE))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void annulationExigeUneVentePayeeEtUnMotif() {
        VenteBoutique vente = new VenteBoutique();

        assertThatThrownBy(() -> vente.annuler(" "))
                .isInstanceOf(BadRequestException.class);
    }
}
