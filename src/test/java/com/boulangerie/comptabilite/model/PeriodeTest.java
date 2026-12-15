package com.boulangerie.comptabilite.model;

import com.boulangerie.comptabilite.exception.DateInvalideException;
import com.boulangerie.administration.model.StatutPeriode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeriodeTest {

    @Test
    void creationMensuelleCouvreToutLeMoisCivil() {
        Periode periode = Periode.creerPourMois(YearMonth.of(2026, 2));

        assertThat(periode.getDateDebut()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(periode.getDateFin()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(periode.getStatut()).isEqualTo(StatutPeriode.OUVERTE);
    }

    @Test
    void creationRejetteUnePeriodePartielleOuSurDeuxMois() {
        assertThatThrownBy(() -> Periode.creer(
                LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 1, 31)))
                .isInstanceOf(DateInvalideException.class);
        assertThatThrownBy(() -> Periode.creer(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 2, 28)))
                .isInstanceOf(DateInvalideException.class);
    }

    @Test
    void fermeturePuisReouvertureChangeLeStatut() {
        Periode periode = Periode.creerPourMois(YearMonth.of(2026, 3));

        periode.fermer();
        assertThat(periode.estFermee()).isTrue();

        periode.rouvrir();
        assertThat(periode.estOuverte()).isTrue();
    }

    @Test
    void clotureRefuseUnePeriodeSansResultat() {
        Periode periode = Periode.creerPourMois(YearMonth.of(2026, 4));
        periode.fermer();

        assertThatThrownBy(periode::cloturer)
                .isInstanceOf(IllegalStateException.class);
    }
}
