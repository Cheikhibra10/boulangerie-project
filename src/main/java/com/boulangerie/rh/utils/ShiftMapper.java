package com.boulangerie.rh.utils;

import com.boulangerie.rh.model.Presence;
import com.boulangerie.rh.model.StatutPresence;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.boulangerie.rh.utils.ShiftMapper.Anomaly.Kind.*;


/**
 * Anti-corruption layer: Presence (JPA) -> Shift (domain).
 * Only PRESENT / RETARD rows carry paid hours. Bad rows become explicit anomalies, never silently dropped.
 */
public final class ShiftMapper {

    private ShiftMapper() {}

    public record Anomaly(LocalDate date, Kind kind) {
        public enum Kind { MISSING_CLOCK_IN, MISSING_CLOCK_OUT, ZERO_LENGTH, DEPART_BEFORE_ARRIVAL, TOO_LONG, OVERLAP }
    }

    public record Result(List<Shift> shifts, List<Anomaly> anomalies) {}

    public static Result fromPresences(List<Presence> presences) {
        List<Shift> shifts = new ArrayList<>();
        List<Anomaly> anomalies = new ArrayList<>();

        for (Presence p : presences) {
            if (p.getStatut() != StatutPresence.PRESENT && p.getStatut() != StatutPresence.RETARD) {
                continue; // ABSENT / CONGE: no worked hours
            }
            LocalDate date = p.getDate();
            if (p.getHeureArrivee() == null) { anomalies.add(new Anomaly(date, MISSING_CLOCK_IN)); continue; }
            if (p.getHeureDepart() == null) { anomalies.add(new Anomaly(date, MISSING_CLOCK_OUT)); continue; }

            LocalDateTime start = date.atTime(p.getHeureArrivee());
            LocalDate endDay = p.isDepartLendemain() ? date.plusDays(1) : date; // explicit, never inferred
            LocalDateTime end = endDay.atTime(p.getHeureDepart());

            if (end.equals(start)) { anomalies.add(new Anomaly(date, ZERO_LENGTH)); continue; }
            if (end.isBefore(start)) { anomalies.add(new Anomaly(date, DEPART_BEFORE_ARRIVAL)); continue; }
            if (Duration.between(start, end).compareTo(Shift.MAX_DURATION) > 0) {
                anomalies.add(new Anomaly(date, TOO_LONG));
                continue;
            }
            shifts.add(new Shift(start, end));
        }

        shifts.sort(Comparator.comparing(Shift::start));
        for (int i = 1; i < shifts.size(); i++) {
            if (shifts.get(i).start().isBefore(shifts.get(i - 1).end())) {
                anomalies.add(new Anomaly(shifts.get(i).start().toLocalDate(), OVERLAP)); // e.g. night shift running into next day's shift
            }
        }
        return new Result(List.copyOf(shifts), List.copyOf(anomalies));
    }
}