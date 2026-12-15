package com.boulangerie.rh.model;

import com.boulangerie.shared.exception.BadRequestException;
import com.boulangerie.shared.model.AbstractAuditingEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
        name = "presences",
        indexes = {
                @Index(name = "idx_presence_employe_id", columnList = "employe_id"),
                @Index(name = "idx_presence_date", columnList = "date"),
                @Index(name = "idx_presence_statut", columnList = "statut")
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_presence_employe_date",
                        columnNames = {"employe_id", "date"}
                )
        }
)
@Getter
@Setter
@Accessors(chain = true)
public class Presence extends AbstractAuditingEntity {

    /** Longest plausible single service; also used by the payroll logic (Shift). */
    public static final Duration DUREE_MAX = Duration.ofHours(16);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employe_id", nullable = false)
    private Employe employe;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPresence statut = StatutPresence.PRESENT;

    @Column(name = "heure_arrivee")
    private LocalTime heureArrivee;

    @Column(name = "heure_depart")
    private LocalTime heureDepart;

    /** True when the departure happens the calendar day AFTER {@code date} (equipe NUIT). Explicit, never guessed at payroll time. */
    @Column(name = "depart_lendemain", nullable = false)
    private boolean departLendemain = false;

    public void valider() {
        if (date == null) {
            throw new BadRequestException("La date de présence est obligatoire.");
        }
        if (statut == null) {
            throw new BadRequestException("Le statut de présence est obligatoire.");
        }
        // ABSENT / CONGE legitimately have no hours; only PRESENT / RETARD need them.
        boolean exigeHeures = statut == StatutPresence.PRESENT || statut == StatutPresence.RETARD;
        if (exigeHeures && heureArrivee == null && heureDepart == null) {
            throw new BadRequestException("Au moins une heure d'arrivée ou de départ doit être renseignée.");
        }
        if (departLendemain && (heureArrivee == null || heureDepart == null)) {
            throw new BadRequestException("Un départ le lendemain nécessite une heure d'arrivée et de départ.");
        }
        verifierCoherenceHoraires(heureArrivee, heureDepart, departLendemain);
    }

    public void enregistrerArrivee(LocalTime heure) {
        if (heure == null) {
            throw new BadRequestException("L'heure d'arrivée est obligatoire.");
        }
        if(heureArrivee != null) {
            throw new BadRequestException("L'arrivée est déjà pointée pour cette date.");
        }
        this.heureArrivee = heure;
        if (this.statut == null){
            this.statut = StatutPresence.PRESENT;
        }
    }

    public void enregistrerDepart(LocalTime heure, boolean lendemain) {
        if (heure == null) {
            throw new BadRequestException("L'heure de départ est obligatoire.");
        }
        if (this.heureDepart != null) {
            throw new BadRequestException("Le départ est déjà pointé pour cette date.");
        }
        verifierCoherenceHoraires(heureArrivee, heure, lendemain);
        this.heureDepart = heure;
        this.departLendemain = lendemain;
        if (this.statut == null){
            this.statut = StatutPresence.PRESENT;
        }
    }

    private static void verifierCoherenceHoraires(LocalTime arrivee, LocalTime depart, boolean lendemain) {
        if (arrivee == null || depart == null) {
            return;
        }
        LocalDateTime debut = LocalDate.EPOCH.atTime(arrivee);
        LocalDateTime fin = (lendemain ? LocalDate.EPOCH.plusDays(1) : LocalDate.EPOCH).atTime(depart);
        if (!fin.isAfter(debut)) {
            throw new BadRequestException(
                    "Le départ doit être postérieur à l'arrivée (service de nuit : indiquer « départ le lendemain »).");
        }
        if (Duration.between(debut, fin).compareTo(DUREE_MAX) > 0) {
            throw new BadRequestException(
                    "Durée de présence supérieure à " + DUREE_MAX.toHours() + " h : vérifier les horaires.");
        }
    }
}