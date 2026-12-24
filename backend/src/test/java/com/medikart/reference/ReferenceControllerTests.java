package com.medikart.reference;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.user.UserRole;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** {@code GET /specialties} and {@code GET /symptoms} (plan 6.7), on the data of the migration. */
class ReferenceControllerTests extends FirebaseApiTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    private MockHttpServletRequestBuilder signedIn(String path) {
        account("uid-reference", UserRole.PATIENT);
        return get(path).header("Authorization", bearer(token("uid-reference").build()));
    }

    @Test
    void listsTheTenSpecialtiesInOrderInFrenchByDefault() throws Exception {
        mockMvc.perform(signedIn("/api/v1/specialties"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].code").value("GENERAL_MEDICINE"))
                .andExpect(jsonPath("$[0].label").value("Médecine générale"))
                .andExpect(jsonPath("$[0].icon").value("stethoscope"))
                .andExpect(jsonPath("$[9].code").value("OPHTHALMOLOGY"))
                .andExpect(jsonPath("$[0].id").doesNotExist());
    }

    @Test
    void translatesToEnglishWhenAskedTo() throws Exception {
        mockMvc.perform(signedIn("/api/v1/symptoms").header("Accept-Language", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("FEVER"))
                .andExpect(jsonPath("$[0].label").value("Fever"))
                .andExpect(jsonPath("$[0].emoji").value("😣"))
                .andExpect(jsonPath("$[1].label").value("Cough"))
                .andExpect(jsonPath("$[1].specialtyCodes[1]").value("PULMONOLOGY"))
                .andExpect(jsonPath("$[3].code").value("NAUSEA"));
    }

    @Test
    void hidesInactiveEntries() throws Exception {
        Document nausea = new Document("code", "NAUSEA");
        mongoTemplate
                .getCollection("symptoms")
                .updateOne(nausea, new Document("$set", new Document("isActive", false)));
        try {
            mockMvc.perform(signedIn("/api/v1/symptoms"))
                    .andExpect(jsonPath("$.length()").value(3));
        } finally {
            mongoTemplate
                    .getCollection("symptoms")
                    .updateOne(nausea, new Document("$set", new Document("isActive", true)));
        }
    }

    @ParameterizedTest(name = "{0} may read the reference data")
    @CsvSource({"PATIENT", "DOCTOR", "ADMIN"})
    void everySpaceMayReadIt(UserRole role) throws Exception {
        account("uid-role", role);
        String authorization = bearer(token("uid-role").build());
        for (String path : new String[] {"/api/v1/specialties", "/api/v1/symptoms"}) {
            mockMvc.perform(get(path).header("Authorization", authorization)).andExpect(status().isOk());
        }
    }

    @Test
    void needsAnAccount() throws Exception {
        mockMvc.perform(get("/api/v1/symptoms")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/specialties")
                        .header("Authorization", bearer(token("nobody").build())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
