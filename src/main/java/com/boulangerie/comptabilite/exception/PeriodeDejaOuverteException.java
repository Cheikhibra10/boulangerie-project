package com.boulangerie.comptabilite.exception;


public class PeriodeDejaOuverteException extends PeriodeException {
    public PeriodeDejaOuverteException(Long periodeId) {
        super(periodeId, "La période est déjà ouverte");
    }
}
