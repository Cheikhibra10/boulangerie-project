package com.boulangerie.rh.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/** Snapshot explaining the overtime / premium part of a payslip. Same columns as before (no migration change). */
@Embeddable
@Getter
@Setter
@Accessors(chain = true)
public class HeuresPaieDetail {

    /** Overtime pay + premiums, already included in salaireBrut. */
    @Column(name = "primes", nullable = false, precision = 15, scale = 2)
    private BigDecimal primes = BigDecimal.ZERO;

    @Column(name = "minutes_travaillees", nullable = false)
    private int minutesTravaillees;

    @Column(name = "minutes_hs15", nullable = false)
    private int minutesHs15;

    @Column(name = "minutes_hs40", nullable = false)
    private int minutesHs40;

    @Column(name = "minutes_nuit", nullable = false)
    private int minutesNuit;

    @Column(name = "minutes_special", nullable = false)
    private int minutesSpecial;

    @Column(name = "montant_hs15", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantHs15 = BigDecimal.ZERO;

    @Column(name = "montant_hs40", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantHs40 = BigDecimal.ZERO;

    @Column(name = "montant_nuit", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantNuit = BigDecimal.ZERO;

    @Column(name = "montant_special", nullable = false, precision = 15, scale = 2)
    private BigDecimal montantSpecial = BigDecimal.ZERO;
}