package com.boulangerie.shared.model;

import java.math.BigDecimal;

public interface Notifiable {

    String libelle();

    BigDecimal montant();

    /** User-facing message; defaults to the event label. */
    default String notificationMessage() {
        return libelle();
    }
}