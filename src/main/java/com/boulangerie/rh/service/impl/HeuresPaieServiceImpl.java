package com.boulangerie.rh.service.impl;


import com.boulangerie.rh.model.HeuresPaieDetail;
import com.boulangerie.rh.model.Presence;
import com.boulangerie.rh.repository.JourFerieRepository;
import com.boulangerie.rh.repository.PresenceRepository;
import com.boulangerie.rh.service.HeuresPaieService;
import com.boulangerie.rh.utils.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HeuresPaieServiceImpl implements HeuresPaieService {

    private final PresenceRepository presenceRepository;
    private final JourFerieRepository jourFerieRepository;
    private final LaborRules rules;
    private final PremiumCalculator premiumCalculator;

    @Override
    public HeuresPaie calculer(Long employeId, LocalDate debut, LocalDate fin, BigDecimal salaireBase) {
        LocalDate chargeDebut = rules.weekStartOnOrBefore(debut);
        LocalDate chargeFin = rules.weekEndOnOrAfter(fin);

        List<Presence> presences = presenceRepository
                .findByEmployeIdAndDateBetweenOrderByDateAsc(employeId, chargeDebut, chargeFin);
        ShiftMapper.Result mapped = ShiftMapper.fromPresences(presences);

        Set<LocalDate> feries = new HashSet<>(jourFerieRepository.findJoursBetween(debut, fin));
        WorkedMinutes minutes = new WorkHoursCalculator(rules, feries::contains)
                .calculate(mapped.shifts(), debut, fin);

        // Only anomalies inside the period block this payslip (older ones belong to their own period).
        List<ShiftMapper.Anomaly> anomalies = mapped.anomalies().stream()
                .filter(a -> !a.date().isBefore(debut) && !a.date().isAfter(fin))
                .toList();

        return new HeuresPaie(minutes, premiumCalculator.compute(minutes, salaireBase), anomalies);
    }

    @Override
    public HeuresPaieDetail detail(HeuresPaie heures) {
        WorkedMinutes m = heures.minutes();
        PremiumCalculator.Premiums p = heures.premiums();
        return new HeuresPaieDetail()
                .setPrimes(p.total())
                .setMinutesTravaillees(Math.toIntExact(m.total()))
                .setMinutesHs15(Math.toIntExact(m.ot15()))
                .setMinutesHs40(Math.toIntExact(m.ot40()))
                .setMinutesNuit(Math.toIntExact(m.night()))
                .setMinutesSpecial(Math.toIntExact(m.special()))
                .setMontantHs15(p.ot15())
                .setMontantHs40(p.ot40())
                .setMontantNuit(p.night())
                .setMontantSpecial(p.special());
    }
}