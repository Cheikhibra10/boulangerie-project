package com.boulangerie.rh.utils;

import com.boulangerie.rh.model.Absence;
import com.boulangerie.rh.model.Contrat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Absence days, worked days and salary cut for one period. Pure logic (no I/O).
 * The caller passes ONLY the absences that cost money (AbsenceRepository.findAbsencesDeductibles):
 * unjustified or refused, never cancelled. Day rate: JOURNALIER = base / days in the month,
 * other contracts = base / 26 working days.
 */
public final class AbsenceDeductionCalculator {

    /** Used only for non-JOURNALIER contracts (legacy ouvrable baseline). */
    private static final BigDecimal JOURS_OUVRABLES_PAR_MOIS = new BigDecimal("26");

    public record AbsenceResult(BigDecimal joursAbsents, BigDecimal joursTravailles, BigDecimal retenue) {}

    public AbsenceResult calculer(List<Absence> absencesApprouvees, LocalDate debut, LocalDate fin, Contrat contrat) {
        Integer jourRepos = contrat.isJournalier() ? contrat.getJourRepos() : null;
        BigDecimal joursAbsents = BigDecimal.valueOf(compterJoursAbsents(absencesApprouvees, debut, fin, jourRepos));

        if (!contrat.isJournalier()) {
            BigDecimal taux = contrat.getSalaireBase().divide(JOURS_OUVRABLES_PAR_MOIS, 4, RoundingMode.HALF_UP);
            return new AbsenceResult(
                    joursAbsents,
                    nonNegatif(JOURS_OUVRABLES_PAR_MOIS.subtract(joursAbsents)),
                    taux.multiply(joursAbsents).setScale(2, RoundingMode.HALF_UP));
        }

        // Rule: monthly pay; cut = salaireBase / daysInMonth x absent days
        int joursDuMois = debut.lengthOfMonth();
        BigDecimal tauxJournalier = contrat.getSalaireBase()
                .divide(BigDecimal.valueOf(joursDuMois), 4, RoundingMode.HALF_UP);
        BigDecimal retenue = tauxJournalier.multiply(joursAbsents).setScale(2, RoundingMode.HALF_UP);

        // Expected work days = days in month minus weekly rest days in that month
        long joursRepos = compterJoursRepos(debut, fin, contrat.getJourRepos());
        BigDecimal joursAttendus = BigDecimal.valueOf(joursDuMois - joursRepos);
        return new AbsenceResult(joursAbsents, nonNegatif(joursAttendus.subtract(joursAbsents)), retenue);
    }

    private static long compterJoursAbsents(List<Absence> absences, LocalDate debut, LocalDate fin, Integer jourRepos) {
        long total = 0;
        for (Absence a : absences) {
            LocalDate from = a.getDateDebut().isBefore(debut) ? debut : a.getDateDebut();
            LocalDate to = a.getDateFin().isAfter(fin) ? fin : a.getDateFin();
            total += compterJoursPayables(from, to, jourRepos);
        }
        return total;
    }

    /** Days that reduce pay: every calendar day except the rest day (Sunday when none is configured). */
    private static long compterJoursPayables(LocalDate from, LocalDate to, Integer jourRepos) {
        long count = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            int iso = d.getDayOfWeek().getValue(); // 1=Mon ... 7=Sun
            if (jourRepos != null ? iso != jourRepos : iso != 7) {
                count++;
            }
        }
        return count;
    }

    private static long compterJoursRepos(LocalDate debut, LocalDate fin, Integer jourRepos) {
        if (jourRepos == null) {
            return 0;
        }
        long count = 0;
        for (LocalDate d = debut; !d.isAfter(fin); d = d.plusDays(1)) {
            if (d.getDayOfWeek().getValue() == jourRepos) {
                count++;
            }
        }
        return count;
    }

    private static BigDecimal nonNegatif(BigDecimal v) {
        return v.signum() < 0 ? BigDecimal.ZERO : v;
    }
}