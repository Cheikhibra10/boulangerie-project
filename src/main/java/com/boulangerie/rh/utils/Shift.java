package com.boulangerie.rh.utils;

import com.boulangerie.rh.model.Presence;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/** A worked interval with absolute start/end: no "end before start means +1 day" guessing here. */
public record Shift(LocalDateTime start, LocalDateTime end) {

    public static final Duration MAX_DURATION = Presence.DUREE_MAX;

    public Shift {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start: " + start + " -> " + end);
        }
        if (Duration.between(start, end).compareTo(MAX_DURATION) > 0) {
            throw new IllegalArgumentException("Shift longer than " + MAX_DURATION + ": " + start + " -> " + end);
        }
    }
}