package com.boulangerie.rh.utils;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Immutable rule set. Swap an instance (per convention collective, per legal change)
 * instead of editing static constants. Everything is in minutes: no floating point.
 *
 * Premium meaning: surcharge on top of the base hourly rate (0.15 = +15%).
 */
public record LaborRules(
        long weeklyLegalMinutes,         // 40h  -> up to here: normal
        long weeklyOt15CeilingMinutes,   // 48h  -> 40h..48h: +15%, beyond: +40%
        LocalTime nightStart,            // 22:00
        LocalTime nightEnd,              // 05:00
        DayOfWeek weekStart,
        BigDecimal monthlyHours,         // 173.33
        BigDecimal premiumOt15,
        BigDecimal premiumOt40,
        BigDecimal premiumNight,         // night, ordinary day            (+60%)
        BigDecimal premiumSpecial,       // public holiday, Sunday night   (+100%). Sunday daytime: no premium.
        int currencyScale
) {
    public LaborRules {
        if (weeklyLegalMinutes <= 0 || weeklyOt15CeilingMinutes < weeklyLegalMinutes) {
            throw new IllegalArgumentException("Inconsistent weekly thresholds");
        }
        if (!nightStart.isAfter(nightEnd)) {
            throw new IllegalArgumentException("Night window must wrap midnight (e.g. 22:00 -> 05:00)");
        }
        if (monthlyHours.signum() <= 0) {
            throw new IllegalArgumentException("monthlyHours must be positive");
        }
    }

    /** Weeks straddling a period are needed in full for the weekly overtime thresholds. */
    public LocalDate weekStartOnOrBefore(LocalDate d) {
        return d.with(TemporalAdjusters.previousOrSame(weekStart));
    }

    public LocalDate weekEndOnOrAfter(LocalDate d) {
        return d.with(TemporalAdjusters.nextOrSame(weekStart.minus(1)));
    }

    public static LaborRules senegal() {
        return new LaborRules(
                40 * 60,
                48 * 60,
                LocalTime.of(22, 0),
                LocalTime.of(5, 0),
                DayOfWeek.MONDAY,
                new BigDecimal("173.33"),
                new BigDecimal("0.15"),
                new BigDecimal("0.40"),
                new BigDecimal("0.60"),
                new BigDecimal("1.00"),
                0); // XOF has no minor unit: confirm how your payslips round
    }
}