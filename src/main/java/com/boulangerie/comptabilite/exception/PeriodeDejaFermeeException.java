package com.boulangerie.comptabilite.exception;


public class PeriodeDejaFermeeException extends PeriodeException {
    public PeriodeDejaFermeeException(Long periodeId) {
        super(periodeId, "La période est déjà fermée");
    }
}