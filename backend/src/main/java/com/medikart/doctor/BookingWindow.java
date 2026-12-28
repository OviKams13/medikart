package com.medikart.doctor;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * When a slot may start to be bookable (plan 7.7, report §8.2, ERD RI-03): at least 30 minutes after
 * now and at most 14 × 24 hours after now, both ends included (decision of Bebe, 2026-12-27). "Now"
 * is the server clock.
 */
record BookingWindow(Instant earliest, Instant latest) {

    static final Duration MINIMUM_NOTICE = Duration.ofMinutes(30);
    static final Duration LENGTH = Duration.ofDays(14);

    static BookingWindow at(Instant now) {
        return new BookingWindow(now.plus(MINIMUM_NOTICE), now.plus(LENGTH));
    }

    boolean allows(Instant start) {
        return !start.isBefore(earliest) && !start.isAfter(latest);
    }

    /** The civil days of the doctor that the window touches, in order. */
    List<LocalDate> days(DoctorZone zone) {
        return zone.dateOf(earliest).datesUntil(zone.dateOf(latest).plusDays(1)).toList();
    }
}
