package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.user.UserRole;
import java.time.Instant;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** {@code GET /doctors/{id}/available-days} (plan 7.8). */
class AvailableDaysApiTests extends AvailabilityApiTest {

    // The place point 8 will fill: a Mockito mock answers "nothing booked" unless a test says otherwise
    @MockitoBean
    private BookedPeriods bookedPeriods;

    @Test
    void listsTheDaysWithAFreeSlotInTheDoctorsZone() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));

        call("/api/v1/doctors/" + saved.id() + "/available-days")
                .andExpect(jsonPath("$.timezone").value(LUBUMBASHI))
                .andExpect(jsonPath("$.days[0]").value("2027-01-06"))
                .andExpect(jsonPath("$.days[1]").value("2027-01-13"))
                .andExpect(jsonPath("$.days.length()").value(2));
    }

    @Test
    void aDayWhoseSlotsAreAllBookedIsNotAvailable() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));
        // one period over the whole first Wednesday's range, 07:00-08:00 UTC
        when(bookedPeriods.between(eq(saved.id()), any(), any()))
                .thenReturn(List.of(
                        new Slot(Instant.parse("2027-01-06T07:00:00Z"), Instant.parse("2027-01-06T08:00:00Z"))));

        assertThat(days(saved)).containsExactly("2027-01-13");
    }

    @Test
    void anUnlistedUnknownOrBadIdIsNotFound() throws Exception {
        Doctor hidden = doctors.insert(newDoctor(LUBUMBASHI, false)
                .withSchedule(List.of(range(ScheduleDay.WED, "09:00", "10:00")), List.of()));
        Doctor noSchedule = doctors.insert(newDoctor(LUBUMBASHI, true));

        for (String id : List.of(hidden.id(), noSchedule.id(), new ObjectId().toHexString(), "not-an-id")) {
            mockMvc.perform(get("/api/v1/doctors/" + id + "/available-days").header("Authorization", patient()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @ParameterizedTest
    @CsvSource({"DOCTOR", "ADMIN"})
    void isForPatientsOnly(UserRole role) throws Exception {
        account("uid-other", role);

        mockMvc.perform(get("/api/v1/doctors/" + new ObjectId().toHexString() + "/available-days")
                        .header("Authorization", bearer(token("uid-other").build())))
                .andExpect(status().isForbidden());
    }

    @Test
    void needsAToken() throws Exception {
        mockMvc.perform(get("/api/v1/doctors/x/available-days")).andExpect(status().isUnauthorized());
    }

    @Test
    void isInTheOpenApiDocument() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/doctors/{id}/available-days'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.AvailableDaysResponse.required")
                        .isArray());
    }
}
