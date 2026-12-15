package com.boulangerie.rh.utils;

import com.boulangerie.rh.model.Absence;
import com.boulangerie.rh.model.Contrat;
import com.boulangerie.rh.model.TypeContrat;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The calculator receives ONLY deductible absences (unjustified / refused, never cancelled). */
class AbsenceDeductionCalculatorTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 10, 1);   // 31 days, 4 Sundays
    private static final LocalDate FIN = LocalDate.of(2026, 10, 31);

    private final AbsenceDeductionCalculator calc = new AbsenceDeductionCalculator();

    private static Absence absence(LocalDate from, LocalDate to) {
        return new Absence().setDateDebut(from).setDateFin(to);
    }

    private static LocalDate oct(int day) { return LocalDate.of(2026, 10, day); }

    private static Contrat journalier() {
        return new Contrat().setType(TypeContrat.JOURNALIER).setJourRepos(7).setSalaireBase(new BigDecimal("310000"));
    }

    private static Contrat cdi() {
        return new Contrat().setType(TypeContrat.CDI).setSalaireBase(new BigDecimal("260000"));
    }

    @Test
    void journalier_threeDeductibleDays() {
        var r = calc.calculer(List.of(absence(oct(19), oct(21))), DEBUT, FIN, journalier());
        assertThat(r.joursAbsents()).isEqualByComparingTo("3");
        assertThat(r.joursTravailles()).isEqualByComparingTo("24");   // 31 - 4 Sundays - 3
        assertThat(r.retenue()).isEqualByComparingTo("30000.00");     // 310000 / 31 x 3
    }

    @Test
    void journalier_restDayInsideTheAbsenceIsNotCounted() {
        var r = calc.calculer(List.of(absence(oct(17), oct(19))), DEBUT, FIN, journalier()); // Sat, Sun (rest), Mon
        assertThat(r.joursAbsents()).isEqualByComparingTo("2");
        assertThat(r.retenue()).isEqualByComparingTo("20000.00");
    }

    @Test
    void absenceStartingBeforeThePeriodIsClipped() {
        var r = calc.calculer(List.of(absence(LocalDate.of(2026, 9, 28), oct(2))), DEBUT, FIN, journalier());
        assertThat(r.joursAbsents()).isEqualByComparingTo("2"); // Oct 1-2 only
    }

    @Test
    void nonJournalier_isDeducted_atBaseOver26PerWorkingDay() {
        var r = calc.calculer(List.of(absence(oct(19), oct(21))), DEBUT, FIN, cdi());
        assertThat(r.joursTravailles()).isEqualByComparingTo("23");   // 26 - 3
        assertThat(r.retenue()).isEqualByComparingTo("30000.00");     // 260000 / 26 x 3
    }

    @Test
    void noDeductibleAbsence_noCut() {
        var r = calc.calculer(List.of(), DEBUT, FIN, journalier());
        assertThat(r.retenue()).isEqualByComparingTo("0");
        assertThat(r.joursTravailles()).isEqualByComparingTo("27");
    }
}