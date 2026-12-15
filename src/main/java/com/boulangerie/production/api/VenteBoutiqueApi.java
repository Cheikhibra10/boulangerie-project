package com.boulangerie.production.api;

import java.time.LocalDate;

public interface VenteBoutiqueApi {

    /**
     * @return true if there is ≥1 BOUTIQUE line for the day
     *         and all have quantiteDisponible ≤ 0
     */
    boolean canCaissierLeave(LocalDate date);
}