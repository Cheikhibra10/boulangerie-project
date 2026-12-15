package com.boulangerie.rh.service;

import com.boulangerie.rh.dto.CreatePresenceRequest;
import com.boulangerie.rh.dto.PresenceDto;
import com.boulangerie.rh.dto.PresenceFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalTime;

public interface PresenceService {

    PresenceDto create(CreatePresenceRequest request);

    PresenceDto getById(Long id);
    PresenceDto pointerDepart(Long employeId, LocalDate date, LocalTime heureDepart, boolean departLendemain, boolean parManager);
    /** parManager=false (self-service): server clock only, today only. */
    PresenceDto pointerArrivee(Long employeId, LocalDate date, LocalTime heureArrivee, boolean parManager);
    Page<PresenceDto> search(PresenceFilter filter, Pageable pageable);
}