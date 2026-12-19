package com.boulangerie.livreurs.service.impl;

import com.boulangerie.abonnements.api.AbonnementApi;
import com.boulangerie.abonnements.api.AbonnementStatisticsApi;
import com.boulangerie.administration.api.LivreurLookupApi;
import com.boulangerie.administration.service.LivreurService;
import com.boulangerie.livreurs.dto.*;
import com.boulangerie.livreurs.event.CompteRenduLivreurClotureEvent;
import com.boulangerie.livreurs.exception.QuantiteAbonnementIncoherenteException;
import com.boulangerie.livreurs.mapper.CompteRenduMapper;
import com.boulangerie.livreurs.mapper.LigneCompteRenduMapper;
import com.boulangerie.livreurs.model.*;
import com.boulangerie.livreurs.repository.CompteLivreurJournalierRepository;
import com.boulangerie.livreurs.service.*;
import com.boulangerie.livreurs.specification.CompteLivreurJournalierSpecifications;
import com.boulangerie.production.api.AllocationDetails;
import com.boulangerie.production.api.DistributionServiceApi;
import com.boulangerie.production.api.ProductionAllocationApi;
import com.boulangerie.shared.dto.AutocompleteItemDto;
import com.boulangerie.shared.dto.PageResponse;
import com.boulangerie.shared.exception.BadRequestException;
import com.boulangerie.shared.exception.EntityNotFoundException;
import com.boulangerie.administration.security.CurrentUserService;
import com.boulangerie.shared.model.*;
import com.boulangerie.shared.utils.PageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class CompteRenduLivreurServiceImpl implements CompteRenduLivreurService {

    private final CompteLivreurJournalierRepository journalierRepository;
    private final LivreurService livreurService;
    private final ProductionAllocationApi productionApi;
    private final LivreurLookupApi livreurLookupApi;
    private final CompteLivreurJournalierFactory journalierFactory;
    private final CommissionCalculator commissionCalculator;
    private final VersementLivreurService versementLivreurService;
    private final CompteLivreurService compteLivreurService;
    private final ApplicationEventPublisher publisher;
    private final CompteRenduMapper compteRenduMapper;
    private final LigneCompteRenduMapper ligneMapper;
    private final CurrentUserService currentUserService;
    private final AbonnementApi abonnementApi;
    private final AbonnementStatisticsApi abonnementStatisticsApi;
    private final DistributionServiceApi distributionService;

    @Override
    public CompteRenduDto creerOuRecupererCompteRendu(CompteRenduCreationDto dto) {

        Long livreur = livreurService.findLivreurOrThrow(dto.getLivreurId());
//        verifierDestinationsDisponibles(livreur.getId(), dto.getDate());

        CompteLivreurJournalier journalier = journalierRepository.findByLivreurIdAndDate(livreur, dto.getDate())
                        .orElseGet(() -> journalierFactory.create(livreur, dto.getDate()));
        journalier.verifierNonCloture();
        ajouterLignes(journalier, dto.getLignes());

        log.info("Compte rendu {} préparé avec {} lignes", journalier.getId(), journalier.getLignes().size());
        return compteRenduMapper.toDto(journalier);
    }

    @Override
    public CompteRenduDto cloturerCompteRendu(Long journalierId, ClotureCompteRenduDto dto) {
        CompteLivreurJournalier journalier = findJournalierOrThrow(journalierId);
        journalier.verifierNonCloture();
        verifierQuantiteAbonnementCoherente(journalier);
        VersementLivreur versement = versementLivreurService.creerVersement(journalier, dto);
        journalier.cloturer(versement);
        compteLivreurService.mettreAJourSolde(journalier.getLivreurId(), journalier.getReliquatFin());
        log.info("Compte rendu={} livreur={} total={} reliquat={} clôturé par={}",
                journalier.getId(),
                journalier.getLivreurId(),
                journalier.getTotalAVerser(),
                journalier.getReliquatFin(),
                currentUserService.getCurrentUser().getNom());
        LivreurLookupApi.LivreurInfo livreur = livreurLookupApi.getByIdOrThrow(journalier.getLivreurId());
        publisher.publishEvent(
                new CompteRenduLivreurClotureEvent(
                        journalier.getVersementsDuJour(),
                        TypeMouvement.VERSEMENT_LIVREUR,
                        SensMouvement.ENTREE,
                        TypePaiement.CASH,
                        "Versement du livreur " + livreur.prenom() + " " + livreur.nom()
                                )
        );
        return compteRenduMapper.toDto(journalier);

    }

    /**
     * Règle métier : la somme des qteAbonnement déclarées par le livreur
     * sur l'ensemble de ses lignes doit correspondre exactement à ce qui a
     * été officiellement distribué aux abonnements qui lui sont rattachés
     * pour cette date (canal ABONNEMENT, voir
     * ProductionServiceImpl.distribuerProduction). Comparaison numérique
     * via compareTo (pas equals) pour ignorer les différences d'échelle
     * BigDecimal (10.00 vs 10.0000 doivent être considérés égaux).
     */
    private void verifierQuantiteAbonnementCoherente(CompteLivreurJournalier journalier) {

        BigDecimal declare = journalier.getLignes().stream()
                .map(LigneCompteLivreur::getQteAbonnement)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal attendu = abonnementStatisticsApi.findAbonnementsParLivreur(journalier.getLivreurId()).stream()
                .filter(abonnement -> abonnement.estValidePour(journalier.getDate()))
                .map(abonnement -> distributionService.getQuantiteDistribuee(abonnement.getId(), journalier.getDate()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (declare.compareTo(attendu) != 0) {
            throw new QuantiteAbonnementIncoherenteException(journalier.getLivreurId(), declare, attendu);
        }
    }


    @Override
    @Transactional(readOnly = true)
    public CompteRenduDto getCompteRendu(Long id) {

        return compteRenduMapper.toDto(findJournalierOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompteRenduDto> getHistorique(Long livreurId, LocalDate debut, LocalDate fin, int page, int size) {

        Page<CompteLivreurJournalier> result;
        if (debut != null && fin != null) {
            result = journalierRepository.findByLivreurIdAndDateBetween(livreurId, debut, fin, PageRequest.of(page, size));
        } else {
            result = journalierRepository.findByLivreurIdOrderByDateDesc(livreurId, PageRequest.of(page, size));
        }

        return PageUtils.toPageResponse(result.map(compteRenduMapper::toDto));
    }

    private void ajouterLignes(CompteLivreurJournalier journalier, List<LigneCompteRenduRequestDto> lignes) {

        verifierQuantiteAbonnement(journalier, lignes);

        for (LigneCompteRenduRequestDto dto : lignes) {
            AllocationDetails allocation = productionApi.getAllocation(dto.getDestinationProductionId());
            verifierAllocation(journalier, allocation, dto);
            LigneCompteLivreur ligne = ligneMapper.toEntity(dto);

            BigDecimal prixCommission = commissionCalculator.calculate(
                    journalier.getLivreurId(),
                    allocation.produitId(),
                    journalier.getDate());

            if (dto.getQteLivree().compareTo(allocation.quantite()) > 0) {
                throw new BadRequestException("Quantité supérieure à l'allocation");
            }
            ligne.initialiser(allocation.prixUnitaire(), prixCommission, allocation.destinationId());
            journalier.addLigne(ligne);
        }
    }

    private void verifierQuantiteAbonnement(CompteLivreurJournalier journalier, List<LigneCompteRenduRequestDto> nouvellesLignes) {

        List<Long> abonnementIds = abonnementApi.findIdsByLivreurId(journalier.getLivreurId());

        BigDecimal nouvellementDeclare = nouvellesLignes.stream()
                .map(LigneCompteRenduRequestDto::getQteAbonnement)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (abonnementIds.isEmpty()) {
            if (nouvellementDeclare.signum() > 0) {
                throw new BadRequestException(
                        "Ce livreur ne dessert aucun abonnement — la quantité abonnement doit être nulle.");
            }
            return;
        }

        BigDecimal quantiteReelle = productionApi.getQuantiteDistribueeAbonnement(abonnementIds, journalier.getDate());

        BigDecimal dejaDeclare = journalier.getLignes().stream()
                .map(LigneCompteLivreur::getQteAbonnement)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDeclare = dejaDeclare.add(nouvellementDeclare);

        if (totalDeclare.compareTo(quantiteReelle) > 0) {
            throw new BadRequestException(
                    "Quantité abonnement déclarée (" + totalDeclare
                            + ") supérieure à la quantité réellement distribuée aux abonnements ce jour-là ("
                            + quantiteReelle + ").");
        }
    }

    private CompteLivreurJournalier findJournalierOrThrow(Long id) {
        return journalierRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Compte rendu introuvable : " + id));
    }

    private void verifierAllocation(
            CompteLivreurJournalier journalier,
            AllocationDetails allocation,
            LigneCompteRenduRequestDto dto) {

        if (!allocation.livreurId().equals(journalier.getLivreurId())) {
            throw new BadRequestException(
                    "Cette destination n'appartient pas au livreur.");
        }

        if (dto.getQteLivree().compareTo(allocation.quantite()) > 0) {
            throw new BadRequestException(
                    "Quantité supérieure à l'allocation.");
        }
    }

    @Transactional(readOnly = true)
    public Page<CompteRenduDto> search(CompteLivreurJournalierFilter filter, Pageable pageable) {
        List<Long> livreurIds = null;

        if (filter.livreurNom() != null && !filter.livreurNom().isBlank()) {
            livreurIds = livreurLookupApi.findIdsByNom(filter.livreurNom());
            if (livreurIds.isEmpty()) {
                return Page.empty(pageable);
            }
        }

        Specification<CompteLivreurJournalier> spec =
                CompteLivreurJournalierSpecifications.withFilters(
                        filter.statut(),
                        livreurIds,
                        filter.dateDebut(),
                        filter.dateFin()
                );

        return journalierRepository
                .findAll(spec, pageable)
                .map(compteRenduMapper::toDto);
    }

    @Transactional(readOnly = true)
    public List<AutocompleteItemDto> autocomplete(String q) {
        if (q == null || q.trim().length() < 2) {
            return List.of();
        }

        List<Long> livreurIds = livreurLookupApi.findIdsByNom(q);
        if (livreurIds.isEmpty()) {
            return List.of();
        }

        // Batch load names — no N+1
        Map<Long, String> livreurNoms = livreurLookupApi.findNomsByIds(livreurIds);

        Specification<CompteLivreurJournalier> spec = Specification
                .<CompteLivreurJournalier>where(
                        CompteLivreurJournalierSpecifications.livreurIdsIn(livreurIds)
                );

        return journalierRepository
                .findAll(spec, PageRequest.of(0, 15))
                .stream()
                .map(c -> AutocompleteItemDto.of(
                        c.getId(),
                        "CR #" + c.getId() + " - " + c.getDate(),
                        livreurNoms.get(c.getLivreurId())
                ))
                .toList();
    }
}