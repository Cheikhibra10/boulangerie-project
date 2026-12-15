package com.boulangerie.rh.repository;

import com.boulangerie.rh.model.JourFerie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface JourFerieRepository extends JpaRepository<JourFerie, LocalDate> {

    @Query("SELECT j.jour FROM JourFerie j WHERE j.jour BETWEEN :from AND :to")
    List<LocalDate> findJoursBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);
}