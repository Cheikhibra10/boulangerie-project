package com.boulangerie.achats.model;

import com.boulangerie.achats.exception.MontantExcedentaireException;
import com.boulangerie.achats.exception.ValeurInvalideException;
import com.boulangerie.administration.model.Fournisseur;
import com.boulangerie.administration.model.Ingredient;
import com.boulangerie.shared.model.TypePaiement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AchatTest {

    @Test
    void ajoutDeLignesCalculeLeMontantTotal() {
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setNom("Fournisseur A");
        Achat achat = Achat.nouveauAchat(fournisseur);

        achat.ajouterLigne(new Ingredient().setLibelle("Farine"),
                new BigDecimal("10"), new BigDecimal("500"));
        achat.ajouterLigne(new Ingredient().setLibelle("Sucre"),
                new BigDecimal("2"), new BigDecimal("1000"));

        assertThat(achat.getMontantTotal()).isEqualByComparingTo("7000");
        assertThat(achat.getLignes()).hasSize(2);
    }

    @Test
    void ajoutRejetteLesQuantitesOuPrixNonPositifs() {
        Achat achat = Achat.nouveauAchat(new Fournisseur());

        assertThatThrownBy(() ->
                achat.ajouterLigne(new Ingredient(), BigDecimal.ZERO, new BigDecimal("500")))
                .isInstanceOf(ValeurInvalideException.class);
        assertThatThrownBy(() ->
                achat.ajouterLigne(new Ingredient(), BigDecimal.ONE, BigDecimal.ZERO))
                .isInstanceOf(ValeurInvalideException.class);
    }

    @Test
    void receptionPartielleAutoriseToujoursLaModification() {
        Achat achat = Achat.nouveauAchat(new Fournisseur());
        achat.ajouterLigne(new Ingredient(), new BigDecimal("10"), new BigDecimal("500"));
        LigneAchat ligne = achat.getLignes().get(0);
        ligne.setId(1L);

        achat.recevoir(java.util.List.of(
                new com.boulangerie.achats.dto.ReceptionLigneDto(
                        1L, new BigDecimal("4"), BigDecimal.ZERO, null)));

        assertThat(achat.estModifiable()).isTrue();
        assertThat(achat.getMontantRecu()).isEqualByComparingTo("2000");

        achat.modifierLigne(1L, new BigDecimal("12"), new BigDecimal("500"));
    }

    @Test
    void paiementNePeutPasDepasserLeMontantRecu() {
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setNom("Fournisseur A");
        Achat achat = Achat.nouveauAchat(fournisseur);
        achat.ajouterLigne(new Ingredient(), new BigDecimal("10"), new BigDecimal("500"));
        LigneAchat ligne = achat.getLignes().get(0);
        ligne.setId(1L);
        achat.recevoir(java.util.List.of(
                new com.boulangerie.achats.dto.ReceptionLigneDto(
                        1L, new BigDecimal("10"), BigDecimal.ZERO, null)));

        achat.enregistrerPaiement(new BigDecimal("3000"), TypePaiement.CASH);

        assertThat(achat.getMontantPaye()).isEqualByComparingTo("3000");
        assertThat(achat.getRestantDu()).isEqualByComparingTo("2000");
        assertThatThrownBy(() ->
                achat.enregistrerPaiement(new BigDecimal("2001"), TypePaiement.CASH))
                .isInstanceOf(MontantExcedentaireException.class);
    }

    @Test
    void retourDeLigneEstLimiteALaQuantiteAcceptee() {
        Achat achat = Achat.nouveauAchat(new Fournisseur());
        achat.ajouterLigne(new Ingredient(), new BigDecimal("5"), new BigDecimal("100"));
        LigneAchat ligne = achat.getLignes().get(0);
        ligne.setId(1L);
        ligne.recevoir(new BigDecimal("5"), BigDecimal.ZERO, null);

        ligne.retourner(new BigDecimal("2"), "Produit abime");

        assertThat(ligne.getQuantiteAcceptee()).isEqualByComparingTo("3");
        assertThatThrownBy(() -> ligne.retourner(new BigDecimal("4"), "Produit abime"))
                .isInstanceOf(com.boulangerie.shared.exception.BadRequestException.class);
    }
}
