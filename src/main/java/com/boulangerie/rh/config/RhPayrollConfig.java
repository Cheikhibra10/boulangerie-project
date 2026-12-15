package com.boulangerie.rh.config;


import com.boulangerie.rh.utils.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class RhPayrollConfig {

    @Bean
    LaborRules laborRules() {
        return LaborRules.senegal(); // later: DB / @ConfigurationProperties, versioned per period
    }

    @Bean
    AbsenceDeductionCalculator absenceDeductionCalculator() {
        return new AbsenceDeductionCalculator();
    }

    @Bean
    PremiumCalculator premiumCalculator(LaborRules rules) {
        return new PremiumCalculator(rules);
    }

    /** Injected so clock-in/out logic is testable. */
    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}