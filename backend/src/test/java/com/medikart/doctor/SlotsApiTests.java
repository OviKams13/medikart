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

/** {@code GET /doctors/{id}/slots?date=} (plan 7.9). */
class SlotsApiTests extends AvailabilityApiTest {

    // Where point 8 will plug the appointments: "nothing booked" unless a test says otherwise
    @MockitoBean
    private BookedPeriods bookedPeriods;

    @Test
    void returnsTheSlotsOfTheDayAsUtcInstants() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));

        call("/api/v1/doctors/" + saved.id() + "/slots?date=2027-01-06")
                .andExpect(jsonPath("$.date").value("2027-01-06"))
                .andExpect(jsonPath("$.timezone").value(LUBUMBASHI))
                .andExpect(jsonPath("$.slots.length()").value(2))
                .andExpect(jsonPath("$.slots[0].startAt").value("2027-01-06T07:00:00Z"))
                .andExpect(jsonPath("$.slots[0].endAt").value("2027-01-06T07:30:00Z"))
                .andExpect(jsonPath("$.slots[1].startAt").value("2027-01-06T07:30:00Z"));
    }

    @Test
    void anOverlappingBookingRemovesEverySlotItTouches() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "11:00"));
        // 09:15-10:00 local: cuts 09:00 and 09:30, leaves 10:00 which only touches its end
        when(bookedPeriods.between(eq(saved.id()), any(), any()))
                .thenReturn(List.of(
                        new Slot(Instant.parse("2027-01-06T07:15:00Z"), Instant.parse("2027-01-06T08:00:00Z"))));

        assertThat(starts(saved, "2027-01-06")).containsExactly("2027-01-06T08:00:00Z", "2027-01-06T08:30:00Z");
    }

    @ParameterizedTest(name = "{0} is outside the window")
    @CsvSource({"2026-12-30", "2027-01-20", "2030-01-02"})
    void aDateOutsideTheWindowHasNoSlot(String wednesday) throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));

        assertThat(starts(saved, wednesday)).isEmpty();
    }

    @ParameterizedTest(name = "date=\"{0}\" is malformed")
    @CsvSource(value = {"2027-02-30", "06/01/2027", "''"})
    void refusesAnUnreadableDate(String date) throws Exception {
        mockMvc.perform(get("/api/v1/doctors/" + new ObjectId().toHexString() + "/slots")
                        .param("date", date)
                        .header("Authorization", patient()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void needsADate() throws Exception {
        mockMvc.perform(get("/api/v1/doctors/x/slots").header("Authorization", patient()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anUnlistedOrUnknownDoctorIsNotFound() throws Exception {
        Doctor hidden = doctors.insert(newDoctor(LUBUMBASHI, false));

        for (String id : new String[] {hidden.id(), new ObjectId().toHexString()}) {
            mockMvc.perform(get("/api/v1/doctors/" + id + "/slots?date=2027-01-06")
                            .header("Authorization", patient()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @ParameterizedTest
    @CsvSource({"DOCTOR", "ADMIN"})
    void isForPatientsOnly(UserRole role) throws Exception {
        account("uid-other", role);

        mockMvc.perform(get("/api/v1/doctors/x/slots?date=2027-01-06")
                        .header("Authorization", bearer(token("uid-other").build())))
                .andExpect(status().isForbidden());
    }

    @Test
    void isInTheOpenApiDocument() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/doctors/{id}/slots'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.Slot.required").isArray());
    }
}
