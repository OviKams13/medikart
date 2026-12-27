package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.medikart.clinic.Address;
import com.medikart.clinic.Clinic;
import com.medikart.clinic.ClinicRepository;
import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.testsupport.TestClock;
import com.medikart.user.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.List;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** {@code GET /doctors}, {@code /doctors/search} and {@code /doctors/{id}} (plan 6.8). */
class DoctorCatalogApiTests extends FirebaseApiTest {

    @Autowired
    private DoctorRepository doctors;

    @Autowired
    private ClinicRepository clinics;

    private String clinicId;

    @BeforeEach
    void catalog() {
        doctors.deleteAll();
        clinics.deleteAll();
        clinicId = clinics.insert(new Clinic(
                        null,
                        "Clinique Test",
                        new Address("Quartier Golf", null, null),
                        null,
                        Clinic.DEFAULT_TIMEZONE,
                        true,
                        TestClock.START,
                        TestClock.START))
                .id();
    }

    @AfterEach
    void clean() {
        doctors.deleteAll();
        clinics.deleteAll();
    }

    // ---- list ----------------------------------------------------------------------------------

    @Test
    void ordersRatedDoctorsFirstThenByExperience() throws Exception {
        add("Unrated Junior", "PEDIATRICS", 2, null);
        add("Rated Low", "PEDIATRICS", 30, 3.5);
        add("Unrated Senior", "PEDIATRICS", 20, null);
        add("Rated High", "PEDIATRICS", 1, 4.9);
        add("Rated High Senior", "PEDIATRICS", 9, 4.9);

        assertThat(names(call("/api/v1/doctors")))
                .containsExactly("Rated High Senior", "Rated High", "Rated Low", "Unrated Senior", "Unrated Junior");
    }

    @Test
    void showsOnlyListedDoctors() throws Exception {
        add("Listed", "PEDIATRICS", 5, null);
        doctors.insert(doctor("Unverified", "PEDIATRICS", 5, false, true));
        doctors.insert(doctor("Inactive", "PEDIATRICS", 5, true, false));

        assertThat(names(call("/api/v1/doctors"))).containsExactly("Listed");
        assertThat(names(call("/api/v1/doctors/search?q=unverified"))).isEmpty();
        assertThat(names(call("/api/v1/doctors/search?q=pediatrie"))).containsExactly("Listed");
    }

    @Test
    void aCardHasTheFieldsOfTheDoctorCardInTheRequestedLanguage() throws Exception {
        add("Card Doctor", "PEDIATRICS", 7, null);

        call("/api/v1/doctors")
                .andExpect(jsonPath("$.items[0].fullName").value("Card Doctor"))
                .andExpect(jsonPath("$.items[0].specialty.code").value("PEDIATRICS"))
                .andExpect(jsonPath("$.items[0].specialty.label").value("Pédiatrie"))
                .andExpect(jsonPath("$.items[0].clinicName").value("Clinique Test"))
                .andExpect(jsonPath("$.items[0].fee.amount").value(20))
                .andExpect(jsonPath("$.items[0].fee.currency").value("USD"))
                .andExpect(jsonPath("$.items[0].ratingAvg").doesNotExist())
                .andExpect(jsonPath("$.items[0].yearsExperience").value(7))
                .andExpect(jsonPath("$.items[0].searchKeywords").doesNotExist())
                .andExpect(jsonPath("$.items[0].userId").doesNotExist());
        mockMvc.perform(get("/api/v1/doctors")
                        .header("Authorization", patient())
                        .header("Accept-Language", "en"))
                .andExpect(jsonPath("$.items[0].specialty.label").value("Pediatrics"));
    }

    @Test
    void filtersBySymptomThroughItsSpecialties() throws Exception {
        add("General", "GENERAL_MEDICINE", 1, null);
        add("Lungs", "PULMONOLOGY", 2, null);
        add("Heart", "CARDIOLOGY", 3, null);

        assertThat(names(call("/api/v1/doctors?symptom=COUGH"))).containsExactly("Lungs", "General");
        assertThat(names(call("/api/v1/doctors?symptom=FEVER"))).containsExactly("General");
        assertThat(names(call("/api/v1/doctors?specialty=CARDIOLOGY"))).containsExactly("Heart");
        assertThat(names(call("/api/v1/doctors?symptom=COUGH&specialty=PULMONOLOGY")))
                .containsExactly("Lungs");
        assertThat(names(call("/api/v1/doctors?symptom=COUGH&specialty=CARDIOLOGY")))
                .isEmpty();
        assertThat(names(call("/api/v1/doctors?symptom=UNKNOWN"))).isEmpty();
    }

    @Test
    void pagesWithoutRepeatingOrLosingADoctor() throws Exception {
        for (int i = 0; i < 23; i++) {
            add(String.format("Doctor %02d", i), "PEDIATRICS", 5, null);
        }

        ResultActions first = call("/api/v1/doctors");
        first.andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.hasNext").value(true));
        ResultActions second = call("/api/v1/doctors?page=1");
        second.andExpect(jsonPath("$.hasNext").value(false));

        assertThat(names(first)).hasSize(20).startsWith("Doctor 00", "Doctor 01");
        assertThat(names(second)).containsExactly("Doctor 20", "Doctor 21", "Doctor 22");
        call("/api/v1/doctors?size=23").andExpect(jsonPath("$.hasNext").value(false));
    }

    @ParameterizedTest(name = "{0} is refused")
    @CsvSource({"size=51", "size=0", "page=-1", "page=10001", "sort=name"})
    void refusesInvalidPagination(String parameter) throws Exception {
        mockMvc.perform(get("/api/v1/doctors?" + parameter).header("Authorization", patient()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    // ---- search --------------------------------------------------------------------------------

    @Test
    void searchPutsNamePrefixesFirstThenWordMatchesWithoutDuplicates() throws Exception {
        add("Toux Mwamba", "CARDIOLOGY", 1, null); // prefix "toux"
        add("Lungs Doctor", "PULMONOLOGY", 30, 4.0); // keyword "toux", higher in Top order
        add("Heart Doctor", "CARDIOLOGY", 30, 5.0); // no match

        assertThat(names(call("/api/v1/doctors/search?q=toux"))).containsExactly("Toux Mwamba", "Lungs Doctor");
    }

    @Test
    void searchIgnoresAccentsCaseAndFindsOtherWordsOfTheName() throws Exception {
        add("Éloïse Kabeya", "PEDIATRICS", 1, null);

        for (String query : List.of("eloi", "ELOÏ", "kabeya", "pédiatrie", "pediatrics")) {
            assertThat(names(call("/api/v1/doctors/search?q=" + query)))
                    .as(query)
                    .containsExactly("Éloïse Kabeya");
        }
        assertThat(names(call("/api/v1/doctors/search?q=zzz"))).isEmpty();
    }

    @Test
    void searchTreatsWhatIsTypedAsText() throws Exception {
        add("Abel Kasongo", "PEDIATRICS", 1, null);

        assertThat(names(call("/api/v1/doctors/search?q=.*"))).isEmpty();
        assertThat(names(call("/api/v1/doctors/search?q=((("))).isEmpty();
    }

    @Test
    void searchPagesAcrossBothGroups() throws Exception {
        add("Toux A", "CARDIOLOGY", 1, null);
        add("Toux B", "CARDIOLOGY", 1, null);
        add("Toux C", "CARDIOLOGY", 1, null);
        add("Lungs D", "PULMONOLOGY", 1, null);
        add("Lungs E", "PULMONOLOGY", 1, null);

        assertThat(names(call("/api/v1/doctors/search?q=toux&size=2"))).containsExactly("Toux A", "Toux B");
        assertThat(names(call("/api/v1/doctors/search?q=toux&size=2&page=1"))).containsExactly("Toux C", "Lungs D");
        ResultActions last = call("/api/v1/doctors/search?q=toux&size=2&page=2");
        last.andExpect(jsonPath("$.hasNext").value(false));
        assertThat(names(last)).containsExactly("Lungs E");
    }

    @ParameterizedTest(name = "q=\"{0}\" is too short")
    @CsvSource(value = {"a", "''", "'  b  '"})
    void searchNeedsTwoCharacters(String query) throws Exception {
        mockMvc.perform(get("/api/v1/doctors/search").param("q", query).header("Authorization", patient()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("QUERY_TOO_SHORT"));
    }

    @Test
    void searchWithoutAQueryIsMalformed() throws Exception {
        mockMvc.perform(get("/api/v1/doctors/search").header("Authorization", patient()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    // ---- profile -------------------------------------------------------------------------------

    @Test
    void returnsTheProfileWithTheClinic() throws Exception {
        Doctor saved = add("Profile Doctor", "PEDIATRICS", 11, null);

        call("/api/v1/doctors/" + saved.id())
                .andExpect(jsonPath("$.id").value(saved.id()))
                .andExpect(jsonPath("$.fullName").value("Profile Doctor"))
                .andExpect(jsonPath("$.about").value("About Profile Doctor"))
                .andExpect(jsonPath("$.clinic.name").value("Clinique Test"))
                .andExpect(jsonPath("$.clinic.addressLine").value("Quartier Golf"))
                .andExpect(jsonPath("$.clinic.city").value("Lubumbashi"))
                .andExpect(jsonPath("$.timezone").value("Africa/Lubumbashi"))
                .andExpect(jsonPath("$.slotDurationMin").value(30))
                .andExpect(jsonPath("$.patientsCount").value(0))
                .andExpect(jsonPath("$.reviewsCount").value(0))
                .andExpect(jsonPath("$.userId").doesNotExist())
                .andExpect(jsonPath("$.isVerified").doesNotExist());
    }

    @Test
    void anUnlistedUnknownOrBadIdIsNotFound() throws Exception {
        Doctor hidden = doctors.insert(doctor("Hidden", "PEDIATRICS", 1, false, true));

        for (String id : List.of(hidden.id(), new ObjectId().toHexString(), "not-an-id")) {
            mockMvc.perform(get("/api/v1/doctors/" + id).header("Authorization", patient()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
    }

    @Test
    void aProfileWithoutAnActiveClinicSendsNull() throws Exception {
        Doctor saved = add("Lonely Doctor", "PEDIATRICS", 3, null);
        Clinic clinic = clinics.findById(clinicId).orElseThrow();
        clinics.save(new Clinic(
                clinic.id(),
                clinic.name(),
                clinic.address(),
                clinic.phone(),
                clinic.timezone(),
                false,
                clinic.createdAt(),
                clinic.updatedAt()));

        String body = call("/api/v1/doctors/" + saved.id())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        // The key is there and its value is null: what the generated client type now says.
        assertThat(body).contains("\"clinic\":null");
    }

    // ---- access --------------------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"DOCTOR", "ADMIN"})
    void areForPatientsOnly(UserRole role) throws Exception {
        account("uid-other", role);
        for (String path : List.of("/api/v1/doctors", "/api/v1/doctors/search?q=ab")) {
            mockMvc.perform(get(path)
                            .header("Authorization", bearer(token("uid-other").build())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void needAToken() throws Exception {
        mockMvc.perform(get("/api/v1/doctors")).andExpect(status().isUnauthorized());
    }

    // ---- documentation -------------------------------------------------------------------------

    @Test
    void theDoctorRoutesAreInTheOpenApiDocument() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.DoctorProfileResponse.properties.clinic.oneOf[0].$ref")
                        .value("#/components/schemas/ClinicResponse"))
                .andExpect(jsonPath("$.components.schemas.DoctorProfileResponse.properties.clinic.oneOf[1].type")
                        .value("null"))
                .andExpect(jsonPath("$.paths['/api/v1/doctors'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/doctors/search'].get.responses['422']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/doctors/{id}'].get.responses['404']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.DoctorSummaryResponse.required")
                        .isArray())
                .andExpect(jsonPath("$.components.schemas.DoctorProfileResponse.required")
                        .isArray());
    }

    // ---- helpers -------------------------------------------------------------------------------

    private String patient() {
        if (users.findByFirebaseUid("uid-patient").isEmpty()) {
            account("uid-patient", UserRole.PATIENT);
        }
        return bearer(token("uid-patient").build());
    }

    private ResultActions call(String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", patient())).andExpect(status().isOk());
    }

    private List<String> names(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.items[*].fullName");
    }

    private Doctor add(String name, String specialty, int years, Double rating) {
        Doctor saved = doctors.insert(doctor(name, specialty, years, true, true));
        if (rating == null) {
            return saved;
        }
        return doctors.save(new Doctor(
                saved.id(),
                saved.userId(),
                saved.clinicId(),
                saved.specialtyCode(),
                saved.fullName(),
                saved.searchName(),
                saved.photoUrl(),
                saved.about(),
                saved.yearsExperience(),
                saved.fee(),
                saved.timezone(),
                saved.slotDurationMin(),
                saved.weeklySchedule(),
                saved.exceptions(),
                saved.patientsCount(),
                rating,
                1,
                saved.searchKeywords(),
                saved.isVerified(),
                saved.isActive(),
                saved.isListed(),
                saved.invitedAt(),
                saved.firstLoginAt(),
                saved.createdAt(),
                saved.updatedAt()));
    }

    private Doctor doctor(String name, String specialty, int years, boolean verified, boolean active) {
        return Doctor.create(
                        new ObjectId().toHexString(),
                        clinicId,
                        specialty,
                        name,
                        null,
                        "About " + name,
                        years,
                        new Money(20, Currency.USD),
                        Clinic.DEFAULT_TIMEZONE,
                        SlotDuration.MIN_30,
                        verified,
                        active,
                        TestClock.START)
                .withSchedule(
                        List.of(new ScheduleRange(ScheduleDay.MON, LocalTime.of(9, 0), LocalTime.of(12, 0))),
                        List.of());
    }
}
