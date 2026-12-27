package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** At least 30 minutes and at most 14 × 24 hours ahead (plan 7.7, report §8.2). */
class BookingWindowTests {

    private static final Instant NOW = Instant.parse("2027-01-04T08:00:00Z");
    private final BookingWindow window = BookingWindow.at(NOW);

    @Test
    void includesBothEndsToTheMillisecond() {
        Instant earliest = Instant.parse("2027-01-04T08:30:00Z");
        Instant latest = Instant.parse("2027-01-18T08:00:00Z");

        assertThat(window.allows(earliest)).isTrue();
        assertThat(window.allows(earliest.minusMillis(1))).isFalse();
        assertThat(window.allows(latest)).isTrue();
        assertThat(window.allows(latest.plusMillis(1))).isFalse();
    }

    @Test
    void theDaysAreThoseOfTheDoctor() {
        assertThat(window.days(DoctorZone.of("Africa/Lubumbashi")))
                .hasSize(15)
                .startsWith(LocalDate.of(2027, 1, 4))
                .endsWith(LocalDate.of(2027, 1, 18));
    }

    @Test
    void justBeforeMidnightTheFirstDayIsTomorrow() {
        // 23:45 in Lubumbashi: the first bookable instant is 00:15 the next day
        BookingWindow late = BookingWindow.at(Instant.parse("2027-01-04T21:45:00Z"));

        assertThat(late.days(DoctorZone.of("Africa/Lubumbashi"))).startsWith(LocalDate.of(2027, 1, 5));
        assertThat(late.days(DoctorZone.of("Africa/Kinshasa"))).startsWith(LocalDate.of(2027, 1, 4));
    }
}
