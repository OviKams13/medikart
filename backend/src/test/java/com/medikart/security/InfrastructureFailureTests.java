package com.medikart.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.TestcontainersConfiguration;
import com.medikart.testsupport.TestClock;
import com.medikart.testsupport.TestTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A server-side failure while checking a token (Google's keys unreachable, the database down) is
 * not the caller's fault: 500 {@code INTERNAL_ERROR} in the single format, never a 401 (the app
 * logs out on a persistent 401, EF-07).
 */
@SpringBootTest(
        properties = {
            "medikart.firebase.project-id=medikart-test",
            // nothing listens here: Google's keys cannot be fetched
            "medikart.firebase.jwk-set-uri=http://127.0.0.1:1/jwks"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class InfrastructureFailureTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unreachableKeysAreA500NotA401() throws Exception {
        String token = TestTokens.forUid(new TestClock(), "uid-1")
                .phoneSignIn("+243990000001")
                .build();

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void thePublicRoutesDoNotNeedTheKeys() throws Exception {
        mockMvc.perform(get("/api/v1/app-config")).andExpect(status().isOk());
    }
}
