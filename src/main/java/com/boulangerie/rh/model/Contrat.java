package com.boulangerie.rh.model;

import com.boulangerie.shared.exception.BadRequestException;
import com.boulangerie.shared.model.AbstractAuditingEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(
        name = "contrats",
        indexes = {
                @Index(name = "idx_contrat_employe_id", columnList = "employe_id"),
                @Index(name = "idx_contrat_statut", columnList = "statut"),
                @Index(name = "idx_contrat_type", columnList = "type"),
                @Index(name = "idx_contrat_equipe", columnList = "equipe")
        }
)
@Getter
@Setter
@Accessors(chain = true)
public class Contrat extends AbstractAuditingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employe_id", nullable = false)
    private Employe employe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeContrat type;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "salaire_base", nullable = false, precision = 15, scale = 2)
    private BigDecimal salaireBase;

    @Column(length = 100)
    private String poste;

    /** Shift: MATIN / SOIR / NUIT (8h each) */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Equipe equipe;

    /**
     * Weekly rest day for JOURNALIER (ISO: 1 = Monday … 7 = Sunday).
     * Required when type == JOURNALIER.
     */
    @Column(name = "jour_repos")
    private Integer jourRepos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutContrat statut = StatutContrat.ACTIF;

    public boolean isJournalier() {
        return type == TypeContrat.JOURNALIER;
    }

    public void valider() {
        if (dateDebut == null) {
            throw new BadRequestException("La date de début du contrat est obligatoire.");
        }
        if (dateFin != null && dateFin.isBefore(dateDebut)) {
            throw new BadRequestException(
                    "La date de fin ne peut pas être antérieure à la date de début.");
        }
        if (salaireBase == null || salaireBase.signum() <= 0) {
            throw new BadRequestException("Le salaire de base doit être positif.");
        }
        if (type == null) {
            throw new BadRequestException("Le type de contrat est obligatoire.");
        }
        if (type == TypeContrat.CDD && dateFin == null) {
            throw new BadRequestException("Un CDD doit avoir une date de fin.");
        }
        if (type == TypeContrat.JOURNALIER) {
            if (jourRepos == null || jourRepos < 1 || jourRepos > 7) {
                throw new BadRequestException(
                        "Un contrat journalier doit avoir un jour de repos (1=lundi … 7=dimanche).");
            }
        }
    }

    public boolean couvre(LocalDate periodeDebut, LocalDate periodeFin) {
        if (periodeDebut == null || periodeFin == null || dateDebut == null) {
            return false;
        }
        boolean startsBeforePeriodEnds = !dateDebut.isAfter(periodeFin);
        boolean endsAfterPeriodStarts =
                dateFin == null || !dateFin.isBefore(periodeDebut);
        return startsBeforePeriodEnds && endsAfterPeriodStarts;
    }

    public void resilier(LocalDate dateFinEffective) {
        if (statut != StatutContrat.ACTIF) {
            throw new BadRequestException("Seul un contrat actif peut être résilié.");
        }
        this.statut = StatutContrat.RESILIE;
        this.dateFin = dateFinEffective != null ? dateFinEffective : LocalDate.now();
    }

    public void terminer() {
        if (statut != StatutContrat.ACTIF) {
            throw new BadRequestException("Seul un contrat actif peut être terminé.");
        }
        this.statut = StatutContrat.TERMINE;
        if (this.dateFin == null) {
            this.dateFin = LocalDate.now();
        }
    }
}