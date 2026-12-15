package com.boulangerie.comptabilite.exception;


public class PeriodeDejaClotureeException extends PeriodeException {
    public PeriodeDejaClotureeException(Long periodeId) {
        super(periodeId, "La période est déjà clôturée");
    }
}