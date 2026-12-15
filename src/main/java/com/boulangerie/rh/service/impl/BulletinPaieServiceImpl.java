package com.boulangerie.rh.service.impl;

import com.boulangerie.comptabilite.api.PeriodeLookupApi;
import com.boulangerie.rh.dto.BulletinPaieDto;
import com.boulangerie.rh.dto.BulletinPaieFilter;
import com.boulangerie.rh.dto.GenererBulletinRequest;
import com.boulangerie.rh.mapper.BulletinPaieMapper;
import com.boulangerie.rh.model.*;
import com.boulangerie.rh.repository.AbsenceRepository;
import com.boulangerie.rh.repository.BulletinPaieRepository;
import com.boulangerie.rh.repository.ContratRepository;
import com.boulangerie.rh.repository.EmployeRepository;
import com.boulangerie.rh.service.AvanceDeductions;
import com.boulangerie.rh.service.BulletinPaieService;
import com.boulangerie.rh.service.HeuresPaieService;
import com.boulangerie.rh.specification.BulletinPaieSpecifications;
import com.boulangerie.rh.utils.AbsenceDeductionCalculator;
import com.boulangerie.shared.exception.BadRequestException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class BulletinPaieServiceImpl implements BulletinPaieService {

    private final BulletinPaieRepository bulletinPaieRepository;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final AbsenceRepository absenceRepository;
    private final PeriodeLookupApi periodeLookupApi;
    private final BulletinPaieMapper bulletinPaieMapper;
    private final HeuresPaieService heuresPaieService;
    private final AbsenceDeductionCalculator absenceCalculator;
    private final AvanceDeductions avanceDeductions;

    @Override
    public BulletinPaieDto generer(GenererBulletinRequest request) {
        Employe employe = employeRepository.findById(request.employeId())
                .orElseThrow(() -> new EntityNotFoundException("Employé introuvable"));

        if (bulletinPaieRepository.existsByEmployeIdAndPeriodeId(
                employe.getId(), request.periodeId())) {
            throw new BadRequestException(
                    "Un bulletin existe déjà pour cet employé sur cette période.");
        }

        PeriodeLookupApi.PeriodeInfo periode =
                periodeLookupApi.getByIdOrThrow(request.periodeId());

        Contrat contrat = contratRepository
                .findActifCouvrantPeriode(
                        employe.getId(),
                        StatutContrat.ACTIF,
                        periode.dateDebut(),
                        periode.dateFin()
                )
                .orElseThrow(() -> new BadRequestException(
                        "Aucun contrat actif ne couvre la période du %s au %s pour %s."
                                .formatted(
                                        periode.dateDebut(),
                                        periode.dateFin(),
                                        employe.getNomComplet()
                                )
                ));

        if (!contrat.couvre(periode.dateDebut(), periode.dateFin())) {
            throw new BadRequestException(
                    "Le contrat ne couvre pas la période demandée.");
        }

        verifierAbsencesEnAttente(employe.getId(), periode.dateDebut(), periode.dateFin());

        List<Absence> absencesDeductibles = absenceRepository.findAbsencesDeductibles(
                employe.getId(), periode.dateDebut(), periode.dateFin());
        AbsenceDeductionCalculator.AbsenceResult absence =
                absenceCalculator.calculer(absencesDeductibles, periode.dateDebut(), periode.dateFin(), contrat);

        HeuresPaieService.HeuresPaie heures = heuresPaieService.calculer(
                employe.getId(), periode.dateDebut(), periode.dateFin(), contrat.getSalaireBase());
        verifierPointages(heures);

        List<AvanceSalaire> avances = avanceDeductions.aDeduire(employe.getId());
        BigDecimal retenues = (request.retenues() != null ? request.retenues() : BigDecimal.ZERO)
                .add(avanceDeductions.total(avances))
                .add(absence.retenue());

        BulletinPaie bulletin = new BulletinPaie()
                .setEmploye(employe)
                .setContrat(contrat)
                .setPeriodeId(periode.id())
                .setRetenues(retenues)
                .setJoursAbsents(absence.joursAbsents())
                .setJoursTravailles(absence.joursTravailles())
                .setStatut(StatutBulletin.BROUILLON)
                .definirSalaire(contrat.getSalaireBase(), heuresPaieService.detail(heures));

        bulletin.recalculerNet();
        BulletinPaie saved = bulletinPaieRepository.save(bulletin);
        avanceDeductions.marquerDeduites(avances, saved.getId());

        return toDtoWithPeriode(saved, periode);
    }

    /** A pending request has no pay consequence yet: wait for the manager's decision. */
    private void verifierAbsencesEnAttente(Long employeId, LocalDate debut, LocalDate fin) {
        long enAttente = absenceRepository.countEnAttenteDeDecision(employeId, debut, fin);
        if (enAttente > 0) {
            throw new BadRequestException(enAttente
                    + " absence(s) en attente de décision sur la période : approuvez-les ou refusez-les avant de générer le bulletin.");
        }
    }

    /** Fail fast: never pay on incomplete clock data. */
    private void verifierPointages(HeuresPaieService.HeuresPaie heures) {
        if (!heures.anomalies().isEmpty()) {
            throw new BadRequestException("Pointages à corriger avant génération du bulletin : "
                    + heures.anomalies().stream()
                    .map(a -> a.date() + " (" + a.kind() + ")")
                    .collect(Collectors.joining(", ")));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public BulletinPaieDto getById(Long id) {
        BulletinPaie bulletin = findOrThrow(id);
        PeriodeLookupApi.PeriodeInfo periode =
                periodeLookupApi.getByIdOrThrow(bulletin.getPeriodeId());
        return toDtoWithPeriode(bulletin, periode);
    }

    @Override
    public BulletinPaieDto valider(Long id) {
        BulletinPaie bulletin = findOrThrow(id);
        bulletin.valider();
        return getById(bulletin.getId());
    }

    @Override
    public BulletinPaieDto marquerPaye(Long id, LocalDate datePaiement) {
        BulletinPaie bulletin = findOrThrow(id);
        bulletin.marquerPaye(datePaiement);
        return getById(bulletin.getId());
    }

    @Override
    public BulletinPaieDto annuler(Long id) {
        BulletinPaie bulletin = findOrThrow(id);
        bulletin.annuler();
        avanceDeductions.liberer(bulletin.getId());
        return getById(bulletin.getId());
    }

    @Override
    public void delete(Long id) {
        BulletinPaie bulletin = findOrThrow(id);
        if (bulletin.getStatut() == StatutBulletin.PAYE
                || bulletin.getStatut() == StatutBulletin.VALIDE) {
            throw new BadRequestException(
                    "Un bulletin validé ou payé ne peut pas être supprimé.");
        }
        avanceDeductions.liberer(bulletin.getId());
        bulletinPaieRepository.delete(bulletin);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BulletinPaieDto> search(BulletinPaieFilter filter, Pageable pageable) {
        List<Long> employeIds = null;
        if (filter.employeNom() != null && !filter.employeNom().isBlank()) {
            employeIds = employeRepository.findIdsByNomOrPrenomOrMatricule(filter.employeNom());
            if (employeIds.isEmpty()) {
                return Page.empty(pageable);
            }
        }

        return bulletinPaieRepository
                .findAll(BulletinPaieSpecifications.withFilters(filter, employeIds), pageable)
                .map(b -> {
                    PeriodeLookupApi.PeriodeInfo p =
                            periodeLookupApi.getByIdOrThrow(b.getPeriodeId());
                    return toDtoWithPeriode(b, p);
                });
    }

    // ── helpers ──────────────────────────────────────────────


    private BulletinPaieDto toDtoWithPeriode(
            BulletinPaie bulletin,
            PeriodeLookupApi.PeriodeInfo periode
    ) {
        return bulletinPaieMapper.toDto(
                bulletin,
                periode.dateDebut(),
                periode.dateFin()
        );
    }

    private BulletinPaie findOrThrow(Long id) {
        return bulletinPaieRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Bulletin de paie introuvable: " + id));
    }
}