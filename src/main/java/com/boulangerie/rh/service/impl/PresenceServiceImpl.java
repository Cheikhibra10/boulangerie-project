package com.boulangerie.rh.service.impl;

import com.boulangerie.production.api.VenteBoutiqueApi;
import com.boulangerie.rh.dto.CreatePresenceRequest;
import com.boulangerie.rh.dto.PresenceDto;
import com.boulangerie.rh.dto.PresenceFilter;
import com.boulangerie.rh.mapper.PresenceMapper;
import com.boulangerie.rh.model.Employe;
import com.boulangerie.rh.model.Equipe;
import com.boulangerie.rh.model.Presence;
import com.boulangerie.rh.model.StatutContrat;
import com.boulangerie.rh.model.StatutPresence;
import com.boulangerie.rh.repository.ContratRepository;
import com.boulangerie.rh.repository.EmployeRepository;
import com.boulangerie.rh.repository.PresenceRepository;
import com.boulangerie.rh.service.PresenceService;
import com.boulangerie.rh.specification.PresenceSpecifications;
import com.boulangerie.shared.exception.BadRequestException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PresenceServiceImpl implements PresenceService {

    private final PresenceRepository presenceRepository;
    private final EmployeRepository employeRepository;
    private final ContratRepository contratRepository;
    private final PresenceMapper presenceMapper;
    private final VenteBoutiqueApi venteBoutiqueApi;
    private final Clock clock;

    @Override
    public PresenceDto create(CreatePresenceRequest request) {
        Employe employe = employeRepository.findById(request.employeId())
                .orElseThrow(() -> new EntityNotFoundException("Employé introuvable"));

        if (presenceRepository.existsByEmployeIdAndDate(employe.getId(), request.date())) {
            throw new BadRequestException(
                    "Une présence est déjà enregistrée pour cet employé à cette date.");
        }

        Presence presence = presenceMapper.toEntity(request, employe);
        if (!presence.isDepartLendemain() && departAvantArrivee(presence) && estEquipeNuit(employe.getId())) {
            presence.setDepartLendemain(true); // contract says NUIT: the shift crosses midnight
        }
        presence.valider();

        return presenceMapper.toDto(presenceRepository.save(presence));
    }

    @Override
    public PresenceDto pointerArrivee(Long employeId, LocalDate date, LocalTime heureArrivee, boolean parManager) {
        Employe employe = employeRepository.findById(employeId)
                .orElseThrow(() -> new EntityNotFoundException("Employé introuvable"));

        LocalDateTime maintenant = LocalDateTime.now(clock);
        LocalDate jour;
        LocalTime heure;
        if (parManager) {
            jour = date != null ? date : maintenant.toLocalDate();
            heure = heureArrivee != null ? heureArrivee : maintenant.toLocalTime();
        } else {
            // Self-service: the client can NOT choose the time or another day (payroll depends on it).
            if (heureArrivee != null || (date != null && !date.equals(maintenant.toLocalDate()))) {
                throw new BadRequestException("L'heure d'arrivée est enregistrée automatiquement.");
            }
            jour = maintenant.toLocalDate();
            heure = maintenant.toLocalTime();
        }

        Presence presence = presenceRepository.findByEmployeIdAndDate(employeId, jour)
                .orElseGet(() -> new Presence()
                        .setEmploye(employe)
                        .setDate(jour)
                        .setStatut(StatutPresence.PRESENT));

        presence.enregistrerArrivee(heure);
        return presenceMapper.toDto(presenceRepository.save(presence));
    }

    @Override
    public PresenceDto pointerDepart(Long employeId, LocalDate date, LocalTime heureDepart, boolean departLendemain, boolean parManager) {
        Presence presence = presenceRepository.findByEmployeIdAndDate(employeId, date)
                .orElseThrow(() -> new BadRequestException("Pointer l'arrivée avant le départ."));

        LocalDateTime maintenant = LocalDateTime.now(clock);
        LocalTime heure;
        boolean lendemain;
        if (parManager) {
            heure = heureDepart != null ? heureDepart : maintenant.toLocalTime();
            lendemain = heureDepart != null
                    ? departLendemain || (heure.isBefore(presence.getHeureArrivee() != null ? presence.getHeureArrivee() : LocalTime.MIN)
                    && estEquipeNuit(employeId))
                    : maintenant.toLocalDate().isAfter(date);
        } else {
            // Self-service: the client can NOT choose the time or an arbitrary day (payroll depends on it).
            if (heureDepart != null) {
                throw new BadRequestException("L'heure de départ est enregistrée automatiquement.");
            }
            if (maintenant.toLocalDate().isBefore(date) || maintenant.toLocalDate().isAfter(date.plusDays(1))) {
                throw new BadRequestException("Départ impossible pour cette date.");
            }
            heure = maintenant.toLocalTime();
            lendemain = maintenant.toLocalDate().isAfter(date);
        }

        if (estCaissier(presence.getEmploye())) {
            if (!venteBoutiqueApi.canCaissierLeave(date)) {
                throw new BadRequestException("Fin de service refusée : stock boutique du jour non épuisé.");
            }
        }
        presence.enregistrerDepart(heure, lendemain);
        return presenceMapper.toDto(presenceRepository.save(presence));
    }

    private boolean estEquipeNuit(Long employeId) {
        return contratRepository
                .findFirstByEmployeIdAndStatut(employeId, StatutContrat.ACTIF)
                .map(c -> c.getEquipe() == Equipe.NUIT)
                .orElse(false);
    }

    private static boolean departAvantArrivee(Presence p) {
        return p.getHeureArrivee() != null && p.getHeureDepart() != null
                && p.getHeureDepart().isBefore(p.getHeureArrivee());
    }

    private boolean estCaissier(Employe employe) {
        return contratRepository
                .findFirstByEmployeIdAndStatut(employe.getId(), StatutContrat.ACTIF)
                .map(c -> c.getPoste() != null
                        && c.getPoste().toLowerCase().contains("caissier"))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public PresenceDto getById(Long id) {
        return presenceMapper.toDto(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PresenceDto> search(PresenceFilter filter, Pageable pageable) {
        List<Long> employeIds = null;
        if (filter.employeNom() != null && !filter.employeNom().isBlank()) {
            employeIds = employeRepository.findIdsByNomOrPrenomOrMatricule(filter.employeNom());
            if (employeIds.isEmpty()) {
                return Page.empty(pageable);
            }
        }

        return presenceRepository
                .findAll(PresenceSpecifications.withFilters(filter, employeIds), pageable)
                .map(presenceMapper::toDto);
    }

    private Presence findOrThrow(Long id) {
        return presenceRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Présence introuvable: " + id));
    }
}