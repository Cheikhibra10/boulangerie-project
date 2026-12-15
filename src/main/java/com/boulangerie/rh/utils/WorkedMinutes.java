package com.boulangerie.rh.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact integer minutes. Two independent axes:
 * - weekly bands: normal / ot15 / ot40 (sum = total)
 * - time-of-day class: night / special (each minute is in at most ONE class; Sunday daytime has no premium)
 */
public record WorkedMinutes(long total, long normal, long ot15, long ot40,
                            long night, long special) {

    public WorkedMinutes {
        if (normal + ot15 + ot40 != total) {
            throw new IllegalStateException("Bands must sum to total: " + normal + "+" + ot15 + "+" + ot40 + " != " + total);
        }
        if (night + special > total) {
            throw new IllegalStateException("Time-of-day classes exceed total minutes");
        }
    }

    public static BigDecimal inHours(long minutes) {
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
}