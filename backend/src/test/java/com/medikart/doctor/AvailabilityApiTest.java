package com.medikart.doctor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.testsupport.TestClock;
import com.medikart.user.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Base of the slot API tests (plan 7.8 to 7.10): a patient, doctors with a schedule, and the server
 * clock set to Monday 2027-01-04 at 10:00 in Lubumbashi (08:00 UTC).
 */
abstract class AvailabilityApiTest extends FirebaseApiTest {

    protected static final Instant MONDAY_TEN = Instant.parse("2027-01-04T08:00:00Z");
    protected static final String LUBUMBASHI = "Africa/Lubumbashi";
    protected static final String KINSHASA = "Africa/Kinshasa";

    @Autowired
    protected DoctorRepository doctors;

    @BeforeEach
    void setUpClockAndDoctors() {
        doctors.deleteAll();
        now(MONDAY_TEN);
    }

    @AfterEach
    void removeDoctors() {
        doctors.deleteAll();
    }

    protected void now(Instant instant) {
        clock.advance(Duration.between(clock.instant(), instant));
    }

    protected static ScheduleRange range(ScheduleDay day, String from, String to) {
        return new ScheduleRange(day, LocalTime.parse(from), LocalTime.parse(to));
    }

    protected Doctor doctor(String zone, ScheduleRange... ranges) {
        return doctors.insert(newDoctor(zone, true).withSchedule(List.of(ranges), List.of()));
    }

    protected Doctor newDoctor(String zone, boolean verified) {
        return Doctor.create(
                new ObjectId().toHexString(),
                null,
                "PEDIATRICS",
                "Slot Doctor",
                null,
                null,
                null,
                new Money(20, Currency.USD),
                zone,
                SlotDuration.MIN_30,
                verified,
                true,
                TestClock.START);
    }

    protected ResultActions call(String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", patient())).andExpect(status().isOk());
    }

    protected String patient() {
        if (users.findByFirebaseUid("uid-patient").isEmpty()) {
            account("uid-patient", UserRole.PATIENT);
        }
        // a token issued at the current (test) time
        return bearer(token("uid-patient").build());
    }

    protected List<String> days(Doctor doctor) throws Exception {
        return read(call("/api/v1/doctors/" + doctor.id() + "/available-days"), "$.days");
    }

    /** The start instants of one day, as the API writes them. */
    protected List<String> starts(Doctor doctor, String date) throws Exception {
        return read(call("/api/v1/doctors/" + doctor.id() + "/slots?date=" + date), "$.slots[*].startAt");
    }

    private static List<String> read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }
}
