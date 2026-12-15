package com.boulangerie.rh.repository;

import com.boulangerie.rh.model.Presence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PresenceRepository
        extends JpaRepository<Presence, Long>,
                JpaSpecificationExecutor<Presence> {

    boolean existsByEmployeIdAndDate(Long employeId, LocalDate date);

    Optional<Presence>  findByEmployeIdAndDate(Long employeId, LocalDate date);

    List<Presence> findByEmployeIdAndDateBetweenOrderByDateAsc(Long employeId, LocalDate chargeDebut, LocalDate chargeFin);
}