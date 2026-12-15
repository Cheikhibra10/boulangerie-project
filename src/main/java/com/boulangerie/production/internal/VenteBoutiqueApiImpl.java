package com.boulangerie.production.internal;

import com.boulangerie.production.api.VenteBoutiqueApi;
import com.boulangerie.production.model.CanalDistribution;
import com.boulangerie.production.repository.DestinationProductionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VenteBoutiqueApiImpl implements VenteBoutiqueApi {

    private final DestinationProductionRepository repository;

    @Override
    public boolean canCaissierLeave(LocalDate date) {
        if (date == null) {
            return false;
        }
        long total = repository.countByDateAndCanal(date, CanalDistribution.BOUTIQUE);
        if (total == 0) {
            return false;
        }
        long remaining = repository.countBoutiqueWithStockRemaining(date, CanalDistribution.BOUTIQUE);
        return remaining == 0;
    }
}