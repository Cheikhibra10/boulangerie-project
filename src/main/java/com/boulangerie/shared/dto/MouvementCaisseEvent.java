package com.boulangerie.shared.dto;

import com.boulangerie.shared.model.*;

import java.math.BigDecimal;

public record MouvementCaisseEvent(

        Long caisseId,

        TypeMouvement type,

        SensMouvement sens,

        TypePaiement modePaiement,

        BigDecimal montant,

        String libelle,

        String notificationMessage
) implements Notifiable {

    public MouvementCaisseEvent(
            Long caisseId,
            TypeMouvement type,
            SensMouvement sens,
            TypePaiement modePaiement,
            BigDecimal montant,
            String libelle
    ) {
        this(caisseId, type, sens, modePaiement, montant, libelle, libelle);
    }
}