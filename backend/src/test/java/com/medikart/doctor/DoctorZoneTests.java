package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The two zones of the DRC (plan 7.6, report §8.7). */
class DoctorZoneTests {

    private static final LocalDate DAY = LocalDate.of(2027, 1, 4);
    private static final SlotCalculator.CivilSlot NINE =
            new SlotCalculator.CivilSlot(LocalTime.of(9, 0), LocalTime.of(9, 30));

    @ParameterizedTest(name = "09:00 in {0} is {1}, winter and summer")
    @CsvSource({"Africa/Kinshasa,08:00:00Z", "Africa/Lubumbashi,07:00:00Z"})
    void turnsCivilTimesIntoInstantsWithoutDaylightSaving(String zone, String utc) {
        DoctorZone doctor = DoctorZone.of(zone);

        for (LocalDate date : new LocalDate[] {DAY, LocalDate.of(2027, 7, 5)}) {
            assertThat(doctor.at(date, NINE).startAt()).isEqualTo(Instant.parse(date + "T" + utc));
        }
    }

    @Test
    void theSameInstantCanBeTwoDifferentDays() {
        Instant instant = Instant.parse("2027-01-04T22:30:00Z");

        assertThat(DoctorZone.of("Africa/Kinshasa").dateOf(instant)).isEqualTo(DAY);
        assertThat(DoctorZone.of("Africa/Lubumbashi").dateOf(instant)).isEqualTo(DAY.plusDays(1));
    }

    @Test
    void defaultsToLubumbashi() {
        assertThat(DoctorZone.of(null).id()).isEqualTo(ZoneId.of("Africa/Lubumbashi"));
        assertThat(DoctorZone.of(" ").id()).isEqualTo(ZoneId.of("Africa/Lubumbashi"));
    }

    @Test
    void theDefaultZoneOfTheMachineChangesNothing() {
        TimeZone before = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));

            assertThat(DoctorZone.of("Africa/Kinshasa").at(DAY, NINE).startAt())
                    .isEqualTo(Instant.parse("2027-01-04T08:00:00Z"));
        } finally {
            TimeZone.setDefault(before);
        }
    }
}
