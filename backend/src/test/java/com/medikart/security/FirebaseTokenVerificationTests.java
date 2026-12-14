package com.medikart.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.common.trace.TraceIdFilter;
import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.testsupport.FirebaseJwks;
import com.medikart.testsupport.TestClock;
import com.medikart.testsupport.TestTokens;
import com.medikart.user.UserRole;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Plan 5.4: a Firebase ID token is accepted only if Google's key signed it and it was issued for
 * this project, still valid, to someone; everything else is 401 {@code UNAUTHENTICATED} in the
 * single error format. Tokens are signed with a local key and Google's keys are served by a local
 * server ({@link FirebaseJwks}): no test calls Google.
 *
 * <p>The route used is {@code GET /users/me}, which any existing account may call, so a 200 means
 * "the token was accepted" and a 401 means "it was refused".
 */
class FirebaseTokenVerificationTests extends FirebaseApiTest {

    private static final String UID = "uid-patient";

    @org.springframework.beans.factory.annotation.Autowired
    private JsonMapper jsonMapper;

    @BeforeEach
    void anAccountExists() {
        account(UID, UserRole.PATIENT);
    }

    @Test
    void aGenuineTokenIsAccepted() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", bearer(token(UID).build())))
                .andExpect(status().isOk());
    }

    @Test
    void noTokenIsA401InTheSingleFormat() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(header().string("Content-Type", "application/json"))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andReturn();

        assertTheSingleFormat(result);
    }

    static Stream<Arguments> refusedTokens() {
        TestClock clockOfTheTest = new TestClock(); // same start as the server clock of FirebaseApiTest
        Function<String, TestTokens> token =
                uid -> TestTokens.forUid(clockOfTheTest, uid).phoneSignIn("+243990000001");
        return Stream.of(
                Arguments.of("not a JWT at all", (Function<String, String>) uid -> "not-a-jwt"),
                Arguments.of("an empty token", (Function<String, String>) uid -> ""),
                Arguments.of("signed by a key that Google never published (same key id)", (Function<String, String>)
                        uid -> token.apply(uid)
                                .signedWith(FirebaseJwks.FOREIGN_KEY, FirebaseJwks.KEY_ID)
                                .build()),
                Arguments.of("signed with an unknown key id", (Function<String, String>) uid -> token.apply(uid)
                        .signedWith(FirebaseJwks.FOREIGN_KEY, "another-key")
                        .build()),
                Arguments.of("no signature (alg none)", (Function<String, String>)
                        uid -> token.apply(uid).buildUnsigned()),
                Arguments.of("HS256 forged with the public key", (Function<String, String>)
                        uid -> token.apply(uid).buildWithHmac()),
                Arguments.of("expired", (Function<String, String>) uid -> token.apply(uid)
                        .claim("iat", TestClock.START.minus(Duration.ofHours(2)).getEpochSecond())
                        .expiresAt(TestClock.START.minus(Duration.ofMinutes(5)))
                        .build()),
                Arguments.of("without expiry", (Function<String, String>)
                        uid -> token.apply(uid).without("exp").build()),
                Arguments.of("not valid yet (nbf)", (Function<String, String>) uid -> token.apply(uid)
                        .claim(
                                "nbf",
                                TestClock.START.plus(Duration.ofMinutes(10)).getEpochSecond())
                        .build()),
                Arguments.of("issued by another Firebase project", (Function<String, String>) uid -> token.apply(uid)
                        .claim("iss", "https://securetoken.google.com/medikart-prod")
                        .claim("aud", "medikart-prod")
                        .build()),
                Arguments.of("wrong audience only", (Function<String, String>)
                        uid -> token.apply(uid).claim("aud", "medikart-prod").build()),
                Arguments.of("wrong issuer only", (Function<String, String>) uid -> token.apply(uid)
                        .claim("iss", "https://accounts.google.com")
                        .build()),
                Arguments.of("without issuer", (Function<String, String>)
                        uid -> token.apply(uid).without("iss").build()),
                Arguments.of("without audience", (Function<String, String>)
                        uid -> token.apply(uid).without("aud").build()),
                Arguments.of("empty subject", (Function<String, String>)
                        uid -> token.apply(uid).claim("sub", "").build()),
                Arguments.of("blank subject", (Function<String, String>)
                        uid -> token.apply(uid).claim("sub", "  ").build()),
                Arguments.of("without subject", (Function<String, String>)
                        uid -> token.apply(uid).without("sub").build()),
                Arguments.of("issued in the future (iat)", (Function<String, String>) uid -> token.apply(uid)
                        .claim(
                                "iat",
                                TestClock.START.plus(Duration.ofMinutes(10)).getEpochSecond())
                        .build()),
                Arguments.of("without auth_time", (Function<String, String>)
                        uid -> token.apply(uid).without("auth_time").build()),
                Arguments.of("auth_time in the future", (Function<String, String>) uid -> token.apply(uid)
                        .authTime(TestClock.START.plus(Duration.ofMinutes(10)))
                        .build()),
                Arguments.of("auth_time that is not a number", (Function<String, String>)
                        uid -> token.apply(uid).claim("auth_time", "yesterday").build()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedTokens")
    void aRefusedTokenIsA401InTheSingleFormat(String description, Function<String, String> tokenOf) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(tokenOf.apply(UID))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andReturn();

        assertTheSingleFormat(result);
        // the reason is for the logs: nothing about the token comes back to the caller
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("auth_time", "audience", "issuer", "signature");
    }

    @Test
    void anotherSchemeThanBearerIsA401() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Basic " + token(UID).build()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void theTokenIsNotReadFromTheQueryString() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .queryParam("access_token", token(UID).build()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aTokenStopsWorkingWhenTheServerClockPassesItsExpiry() throws Exception {
        String token = token(UID).build(); // valid for one hour

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(62)); // beyond the 60 s tolerance
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void aTokenIsStillAcceptedForAFewSecondsAfterItsExpiryToAbsorbClockDifferences() throws Exception {
        // issued an hour before its expiry, as Firebase does: exp is never before iat
        String token = token(UID)
                .claim("iat", TestClock.START.minus(Duration.ofHours(1)).getEpochSecond())
                .expiresAt(TestClock.START.minusSeconds(30))
                .build();

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void thePublicRoutesStayPublicWhateverTokenIsSent() throws Exception {
        for (String route : new String[] {"/api/v1/health", "/api/v1/app-config"}) {
            for (String token : new String[] {
                "garbage",
                token(UID).expiresAt(TestClock.START.minus(Duration.ofDays(1))).build()
            }) {
                mockMvc.perform(get(route).header("Authorization", bearer(token)))
                        .andExpect(status().isOk());
            }
        }
    }

    private void assertTheSingleFormat(MvcResult result) throws Exception {
        JsonNode body = jsonMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("code", "message", "details", "traceId");
        assertThat(body.get("traceId").asString())
                .isNotEmpty()
                .isEqualTo(result.getResponse().getHeader(TraceIdFilter.HEADER));
    }
}
