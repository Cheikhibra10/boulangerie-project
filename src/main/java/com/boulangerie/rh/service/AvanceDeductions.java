package com.boulangerie.rh.service;

import com.boulangerie.rh.model.AvanceSalaire;
import com.boulangerie.rh.model.StatutAvance;
import com.boulangerie.rh.repository.AvanceSalaireRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Salary-advance lifecycle around a payslip: pick, deduct, give back. */
@Component
@RequiredArgsConstructor
public class AvanceDeductions {

    private final AvanceSalaireRepository avanceSalaireRepository;

    public List<AvanceSalaire> aDeduire(Long employeId) {
        return avanceSalaireRepository.findByEmployeIdAndStatut(employeId, StatutAvance.APPROUVEE);
    }

    public BigDecimal total(List<AvanceSalaire> avances) {
        return avances.stream().map(AvanceSalaire::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void marquerDeduites(List<AvanceSalaire> avances, Long bulletinId) {
        avances.forEach(a -> a.marquerDeduite(bulletinId));
    }

    /** Cancelled/deleted payslip: its advances become APPROUVEE again (else the employee never repays them). */
    public void liberer(Long bulletinId) {
        avanceSalaireRepository.findByBulletinId(bulletinId).stream()
                .filter(a -> a.getStatut() == StatutAvance.DEDUITE)
                .forEach(AvanceSalaire::reactiver);
    }
}