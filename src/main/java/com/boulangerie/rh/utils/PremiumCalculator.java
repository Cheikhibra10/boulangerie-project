package com.boulangerie.rh.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Money only. One rounding per payslip line, at the very end. All amounts are ADDED to the contractual base salary.
 *
 * - Overtime (ot15 / ot40): extra work NOT covered by the monthly base, so paid in full: rate x (1 + premium).
 * - Night / special (holiday, Sunday night): hours already inside the base, so surcharge only.
 */
public final class PremiumCalculator {

    private static final BigDecimal SIXTY = BigDecimal.valueOf(60);

    public record Premiums(BigDecimal ot15, BigDecimal ot40, BigDecimal night, BigDecimal special) {
        public BigDecimal total() {
            return ot15.add(ot40).add(night).add(special);
        }
    }

    private final LaborRules rules;

    public PremiumCalculator(LaborRules rules) {
        this.rules = rules;
    }

    public Premiums compute(WorkedMinutes m, BigDecimal baseSalary) {
        return new Premiums(
                line(baseSalary, m.ot15(), BigDecimal.ONE.add(rules.premiumOt15())),
                line(baseSalary, m.ot40(), BigDecimal.ONE.add(rules.premiumOt40())),
                line(baseSalary, m.night(), rules.premiumNight()),
                line(baseSalary, m.special(), rules.premiumSpecial()));
    }

    /** base / monthlyHours * factor * minutes / 60, single division: no intermediate rounding. */
    private BigDecimal line(BigDecimal baseSalary, long minutes, BigDecimal factor) {
        return baseSalary.multiply(factor)
                .multiply(BigDecimal.valueOf(minutes))
                .divide(rules.monthlyHours().multiply(SIXTY), rules.currencyScale(), RoundingMode.HALF_UP);
    }
}