package com.boulangerie.rh.dto;

import java.math.BigDecimal;

public record HeuresPaieDto(
        BigDecimal primes,
        int minutesTravaillees,
        int minutesHs15,
        int minutesHs40,
        int minutesNuit,
        int minutesSpecial,
        BigDecimal montantHs15,
        BigDecimal montantHs40,
        BigDecimal montantNuit,
        BigDecimal montantSpecial
) {}