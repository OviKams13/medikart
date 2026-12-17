package com.medikart.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.testsupport.TestClock;
import com.medikart.user.UserRole;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Plan 5.5: the roles come from {@code users.role} in MongoDB, never from the token. A valid token
 * whose account has the wrong role, no account or a deleted one is refused with 403
 * {@code FORBIDDEN} in the single error format. The test controller stands in for the routes of
 * the three spaces (patient, {@code /doctor/me/...}, {@code /admin/...}), which come later.
 */
@Import(RoleAccessTests.SpaceRoutes.class)
class RoleAccessTests extends FirebaseApiTest {

    @RestController
    static class SpaceRoutes {

        @GetMapping("/api/v1/test-space/patient")
        String patient() {
            return "patient";
        }

        @GetMapping("/api/v1/doctor/me/test-space")
        String doctor() {
            return "doctor";
        }

        @GetMapping("/api/v1/admin/test-space")
        String admin() {
            return "admin";
        }
    }

    private static final String PATIENT_ROUTE = "/api/v1/test-space/patient";
    private static final String DOCTOR_ROUTE = "/api/v1/doctor/me/test-space";
    private static final String ADMIN_ROUTE = "/api/v1/admin/test-space";
    private static final String ACCOUNT_ROUTE = "/api/v1/users/me";

    private int statusOf(String uid, String route) throws Exception {
        return mockMvc.perform(
                        get(route).header("Authorization", bearer(token(uid).build())))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @ParameterizedTest(name = "{0} on {1} → {2}")
    @CsvSource({
        "PATIENT, /api/v1/test-space/patient, 200",
        "DOCTOR,  /api/v1/test-space/patient, 403",
        "ADMIN,   /api/v1/test-space/patient, 403",
        "PATIENT, /api/v1/doctor/me/test-space, 403",
        "DOCTOR,  /api/v1/doctor/me/test-space, 200",
        "ADMIN,   /api/v1/doctor/me/test-space, 403",
        "PATIENT, /api/v1/admin/test-space, 403",
        "DOCTOR,  /api/v1/admin/test-space, 403",
        "ADMIN,   /api/v1/admin/test-space, 200",
        "PATIENT, /api/v1/users/me, 200",
        "DOCTOR,  /api/v1/users/me, 200",
        "ADMIN,   /api/v1/users/me, 200",
        "PATIENT, /actuator/health, 403",
        "DOCTOR,  /actuator/health, 403",
        "ADMIN,   /actuator/health, 200",
    })
    void eachSpaceIsOpenToItsRoleOnly(UserRole role, String route, int expected) throws Exception {
        account("uid-1", role);

        org.assertj.core.api.Assertions.assertThat(statusOf("uid-1", route)).isEqualTo(expected);
    }

    @Test
    void aWrongRoleIsA403InTheSingleFormat() throws Exception {
        account("uid-1", UserRole.PATIENT);

        mockMvc.perform(get(ADMIN_ROUTE)
                        .header("Authorization", bearer(token("uid-1").build())))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Type", "application/json"))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Access denied"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @ParameterizedTest
    @CsvSource({ACCOUNT_ROUTE, PATIENT_ROUTE, DOCTOR_ROUTE, ADMIN_ROUTE})
    void aValidTokenWithoutAnAccountIsA403EverywhereButAtTheAccountCreation(String route) throws Exception {
        mockMvc.perform(get(route)
                        .header(
                                "Authorization",
                                bearer(token("uid-without-account").build())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @ParameterizedTest
    @CsvSource({"PATIENT", "DOCTOR", "ADMIN"})
    void aDeletedAccountKeepsNoAccessWhateverItsRole(UserRole role) throws Exception {
        deletedAccount("uid-deleted", role, TestClock.START.minus(Duration.ofDays(1)));

        for (String route : List.of(ACCOUNT_ROUTE, PATIENT_ROUTE, DOCTOR_ROUTE, ADMIN_ROUTE)) {
            mockMvc.perform(get(route)
                            .header("Authorization", bearer(token("uid-deleted").build())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCOUNT_DELETED"));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "role,          ADMIN",
        "roles,         ADMIN",
        "admin,         true",
        "isAdmin,       true",
        "scope,         ROLE_ADMIN",
        "scp,           admin",
        "authorities,   ROLE_ADMIN",
        "custom_claims, ADMIN",
    })
    void aRoleClaimInTheTokenIsNeverTrusted(String claim, String value) throws Exception {
        account("uid-patient", UserRole.PATIENT);
        String forged = token("uid-patient")
                .claim(claim, value)
                .claim("firebase", Map.of("sign_in_provider", "phone", "role", "ADMIN"))
                .build();

        mockMvc.perform(get(ADMIN_ROUTE).header("Authorization", bearer(forged)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(PATIENT_ROUTE).header("Authorization", bearer(forged)))
                .andExpect(status().isOk());
    }

    @Test
    void aRoleClaimDoesNotTakeRoleAwayEither() throws Exception {
        account("uid-admin", UserRole.ADMIN);
        String token = token("uid-admin").claim("role", "PATIENT").build();

        mockMvc.perform(get(ADMIN_ROUTE).header("Authorization", bearer(token))).andExpect(status().isOk());
    }

    @Test
    void aRoleClaimDoesNotCreateAnAccount() throws Exception {
        String token = token("uid-nobody")
                .claim("role", "ADMIN")
                .claim("roles", List.of("ADMIN"))
                .build();

        mockMvc.perform(get(ADMIN_ROUTE).header("Authorization", bearer(token))).andExpect(status().isForbidden());
        mockMvc.perform(get(PATIENT_ROUTE).header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aChangeOfRoleInTheDatabaseWorksOnTheNextRequestWithTheSameToken() throws Exception {
        var admin = account("uid-1", UserRole.ADMIN);
        String token = token("uid-1").build();

        mockMvc.perform(get(ADMIN_ROUTE).header("Authorization", bearer(token))).andExpect(status().isOk());

        users.save(new com.medikart.user.User(
                admin.id(),
                admin.firebaseUid(),
                UserRole.PATIENT,
                null,
                null,
                null,
                null,
                List.of(),
                admin.locale(),
                null,
                false,
                List.of(),
                admin.createdAt(),
                admin.updatedAt(),
                null,
                null,
                null));
        mockMvc.perform(get(ADMIN_ROUTE).header("Authorization", bearer(token))).andExpect(status().isForbidden());
        mockMvc.perform(get(PATIENT_ROUTE).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void noTokenIsStillA401NotA403() throws Exception {
        for (String route : List.of(ACCOUNT_ROUTE, PATIENT_ROUTE, DOCTOR_ROUTE, ADMIN_ROUTE, "/actuator/health")) {
            mockMvc.perform(get(route))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Test
    void theTwoPublicRoutesStayPublicForEveryKindOfCaller() throws Exception {
        deletedAccount("uid-deleted", UserRole.PATIENT, TestClock.START);
        for (String caller : new String[] {"uid-deleted", "uid-without-account"}) {
            for (String route : new String[] {"/api/v1/health", "/api/v1/app-config"}) {
                mockMvc.perform(get(route)
                                .header("Authorization", bearer(token(caller).build())))
                        .andExpect(status().isOk());
            }
        }
        mockMvc.perform(get("/api/v1/health")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/app-config")).andExpect(status().isOk());
    }
}
