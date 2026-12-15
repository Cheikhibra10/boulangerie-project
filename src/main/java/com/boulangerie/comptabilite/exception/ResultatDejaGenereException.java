package com.boulangerie.comptabilite.exception;


public class ResultatDejaGenereException extends PeriodeException {
    public ResultatDejaGenereException(Long periodeId) {
        super(periodeId, "Un résultat a déjà été généré pour cette période");
    }
}