package com.boulangerie.rh.utils;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Pure, stateless, thread-safe: safe to run per employee in parallel.
 *
 * Contract: {@code shifts} must include every shift of every week that touches [from, to],
 * even the days outside the period. Those days only feed the weekly overtime threshold.
 * Shifts are sliced at midnight, so Sunday/holiday/night/week attribution is per calendar day.
 */
public final class WorkHoursCalculator {

    private final LaborRules rules;
    private final Predicate<LocalDate> publicHoliday;

    public WorkHoursCalculator(LaborRules rules, Predicate<LocalDate> publicHoliday) {
        this.rules = rules;
        this.publicHoliday = publicHoliday;
    }

    public WorkedMinutes calculate(List<Shift> shifts, LocalDate from, LocalDate to) {
        List<Segment> segments = shifts.stream()
                .flatMap(s -> slice(s).stream())
                .sorted(Comparator.comparing(Segment::day))
                .toList();

        Map<LocalDate, Long> consumedByWeek = new HashMap<>();
        long total = 0, normal = 0, ot15 = 0, ot40 = 0, night = 0, special = 0;

        for (Segment seg : segments) {
            LocalDate week = seg.day().with(TemporalAdjusters.previousOrSame(rules.weekStart()));
            long before = consumedByWeek.getOrDefault(week, 0L);
            long after = before + seg.minutes();
            consumedByWeek.put(week, after);

            if (seg.day().isBefore(from) || seg.day().isAfter(to)) {
                continue; // counted toward the weekly threshold only
            }

            total += seg.minutes();
            normal += overlap(before, after, 0, rules.weeklyLegalMinutes());
            ot15 += overlap(before, after, rules.weeklyLegalMinutes(), rules.weeklyOt15CeilingMinutes());
            ot40 += overlap(before, after, rules.weeklyOt15CeilingMinutes(), Long.MAX_VALUE);

            // Time-of-day class: exclusive, the highest-rate rule wins (no stacking of night + Sunday/holiday).
            // Sunday daytime earns no premium, so it needs no class.
            long nightMin = seg.nightMinutes();
            if (publicHoliday.test(seg.day())) {
                special += seg.minutes();                       // holiday: whole day
            } else if (seg.day().getDayOfWeek() == DayOfWeek.SUNDAY) {
                special += nightMin;                            // Sunday night
            } else {
                night += nightMin;                              // ordinary night
            }
        }
        return new WorkedMinutes(total, normal, ot15, ot40, night, special);
    }

    // ── internals ────────────────────────────────────────────

    private record Segment(LocalDate day, long minutes, long nightMinutes) {}

    /** Splits a shift at midnight into per-calendar-day segments. Truncates to whole minutes. */
    private List<Segment> slice(Shift shift) {
        List<Segment> out = new ArrayList<>(2);
        LocalDateTime cursor = shift.start();
        while (cursor.isBefore(shift.end())) {
            LocalDate day = cursor.toLocalDate();
            LocalDateTime midnight = day.plusDays(1).atStartOfDay();
            LocalDateTime to = shift.end().isBefore(midnight) ? shift.end() : midnight;
            out.add(new Segment(day, Duration.between(cursor, to).toMinutes(), nightMinutes(day, cursor, to)));
            cursor = to;
        }
        return out;
    }

    private long nightMinutes(LocalDate day, LocalDateTime from, LocalDateTime to) {
        return overlapMinutes(from, to, day.atStartOfDay(), day.atTime(rules.nightEnd()))
             + overlapMinutes(from, to, day.atTime(rules.nightStart()), day.plusDays(1).atStartOfDay());
    }

    private static long overlap(long a1, long a2, long b1, long b2) {
        return Math.max(0, Math.min(a2, b2) - Math.max(a1, b1));
    }

    private static long overlapMinutes(LocalDateTime a1, LocalDateTime a2, LocalDateTime b1, LocalDateTime b2) {
        LocalDateTime s = a1.isAfter(b1) ? a1 : b1;
        LocalDateTime e = a2.isBefore(b2) ? a2 : b2;
        return e.isAfter(s) ? Duration.between(s, e).toMinutes() : 0;
    }
}