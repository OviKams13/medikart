package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.medikart.TestcontainersConfiguration;
import com.medikart.common.error.ApiException;
import com.medikart.common.error.ErrorCode;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** The schedule rules are applied to every write of a doctor (plan 7.3). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ScheduleWriteTests {

    @Autowired
    private DoctorRepository doctors;

    @AfterEach
    void clean() {
        doctors.deleteAll();
    }

    @Test
    void anInvalidScheduleIsNeverStored() {
        Doctor invalid = Doctor.create(
                        new ObjectId().toHexString(),
                        null,
                        "PEDIATRICS",
                        "A One",
                        null,
                        null,
                        null,
                        new Money(20, Currency.USD),
                        "Africa/Lubumbashi",
                        SlotDuration.MIN_30,
                        true,
                        true,
                        Instant.parse("2026-12-01T08:00:00Z"))
                .withSchedule(
                        List.of(
                                new ScheduleRange(ScheduleDay.MON, LocalTime.of(9, 0), LocalTime.of(11, 0)),
                                new ScheduleRange(ScheduleDay.MON, LocalTime.of(10, 0), LocalTime.of(12, 0))),
                        List.of());

        ApiException refused = catchThrowableOfType(ApiException.class, () -> doctors.insert(invalid));

        assertThat(refused.code()).isEqualTo(ErrorCode.OVERLAPPING_RANGES);
        assertThat(doctors.count()).isZero();
    }
}
