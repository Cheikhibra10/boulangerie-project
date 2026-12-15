package com.boulangerie.rh.service;


import com.boulangerie.rh.model.HeuresPaieDetail;
import com.boulangerie.rh.utils.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface HeuresPaieService {

    record HeuresPaie(WorkedMinutes minutes, PremiumCalculator.Premiums premiums, List<ShiftMapper.Anomaly> anomalies) {}

    /**
     * Hours breakdown and premiums for [debut, fin]. Reads the full ISO weeks around the period so the
     * weekly overtime thresholds are right when a week straddles two periods.
     */
    HeuresPaie calculer(Long employeId, LocalDate debut, LocalDate fin, BigDecimal salaireBase);

    /** Snapshot to store on the payslip (keeps the entity free of domain types). */
    HeuresPaieDetail detail(HeuresPaie heures);
}