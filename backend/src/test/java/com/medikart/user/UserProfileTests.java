package com.medikart.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medikart.testsupport.FirebaseApiTest;
import com.medikart.testsupport.TestClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Plan 5.6: {@code POST}, {@code GET} and {@code PATCH /api/v1/users/me}. */
class UserProfileTests extends FirebaseApiTest {

    private static final String ME = "/api/v1/users/me";

    @Autowired
    private MongoTemplate mongo;

    private static final String CONSENT = "\"consentVersion\":\"1\"";

    /** A creation with the consent; {@code body} holds the other fields, or is {@code null}. */
    private ResultActions postMe(String token, String body) throws Exception {
        return postRaw(token, body == null ? "{" + CONSENT + "}" : "{" + CONSENT + "," + body.substring(1));
    }

    /** The body exactly as given, or no body at all. */
    private ResultActions postRaw(String token, String body) throws Exception {
        var request = post(ME).header("Authorization", bearer(token));
        return mockMvc.perform(
                body == null
                        ? request
                        : request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions patchMe(String token, String body) throws Exception {
        return mockMvc.perform(patch(ME)
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String phoneToken(String uid) {
        return token(uid).phoneSignIn("+243990000001").build();
    }

    // --- POST: creation ------------------------------------------------------------------

    @Test
    void aPhoneLoginCreatesAPatientWithTheErdDefaults() throws Exception {
        postMe(phoneToken("uid-1"), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.matchesPattern("[0-9a-f]{24}")))
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.phone").value("+243990000001"))
                .andExpect(jsonPath("$.email").isEmpty())
                .andExpect(jsonPath("$.displayName").isEmpty())
                .andExpect(jsonPath("$.photoUrl").isEmpty())
                .andExpect(jsonPath("$.authProviders[0]").value("phone"))
                .andExpect(jsonPath("$.locale").value("fr"))
                .andExpect(jsonPath("$.timezone").isEmpty())
                .andExpect(jsonPath("$.profileCompleted").value(false))
                .andExpect(jsonPath("$.createdAt").value("2026-12-11T10:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-12-11T10:00:00Z"))
                .andExpect(jsonPath("$.firebaseUid").doesNotExist())
                .andExpect(jsonPath("$.deviceTokens").doesNotExist())
                .andExpect(jsonPath("$.deletedAt").doesNotExist());

        Document stored = mongo.getCollection("users")
                .find(new Document("firebaseUid", "uid-1"))
                .first();
        assertThat(stored.getString("phone")).isEqualTo("+243990000001");
        assertThat(stored.getString("locale")).isEqualTo("fr");
        assertThat(stored.getString("role")).isEqualTo("PATIENT");
        assertThat(stored.getList("authProviders", String.class)).containsExactly("phone");
        assertThat(stored.get("createdAt")).isEqualTo(Date.from(TestClock.START)); // the server clock
        assertThat(stored.containsKey("email")).isFalse();
    }

    @Test
    void aGoogleLoginStoresTheVerifiedEmailInLowercase() throws Exception {
        postMe(token("uid-g").googleSignIn("Jane.Doe@Example.COM", true).build(), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("jane.doe@example.com"))
                .andExpect(jsonPath("$.phone").isEmpty())
                .andExpect(jsonPath("$.authProviders[0]").value("google.com"))
                // the name of the Google account is for the profile screen to propose, not stored here
                .andExpect(jsonPath("$.displayName").isEmpty())
                .andExpect(jsonPath("$.profileCompleted").value(false));
        assertThat(users.findByFirebaseUid("uid-g").orElseThrow().email()).isEqualTo("jane.doe@example.com");
    }

    @Test
    void theLocaleAndTimezoneOfTheDeviceAreStoredAtCreation() throws Exception {
        postMe(phoneToken("uid-1"), "{\"locale\":\"en\",\"timezone\":\"Africa/Lubumbashi\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.timezone").value("Africa/Lubumbashi"));
    }

    @Test
    void theCallerCannotChooseItsRoleItsPhoneOrItsEmail() throws Exception {
        postMe(
                        phoneToken("uid-1"),
                        "{\"role\":\"ADMIN\",\"phone\":\"+33612345678\",\"email\":\"x@y.z\","
                                + "\"profileCompleted\":true,\"firebaseUid\":\"someone-else\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.phone").value("+243990000001"))
                .andExpect(jsonPath("$.email").isEmpty())
                .andExpect(jsonPath("$.profileCompleted").value(false));
        assertThat(users.findByFirebaseUid("someone-else")).isEmpty();
    }

    @Test
    void theSecondCallReturnsTheSameAccountUnchanged() throws Exception {
        String token = phoneToken("uid-1");
        String id = jsonId(postMe(token, null).andExpect(status().isCreated()));

        clock.advance(Duration.ofHours(1));
        postMe(token, "{\"locale\":\"en\",\"timezone\":\"Africa/Kinshasa\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.locale").value("fr"))
                .andExpect(jsonPath("$.timezone").isEmpty())
                .andExpect(jsonPath("$.updatedAt").value("2026-12-11T10:00:00Z"));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void simultaneousFirstCallsStillGiveOneAccount() throws Exception {
        String token = phoneToken("uid-race");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                calls.add(() -> postMe(token, null).andReturn().getResponse().getStatus());
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : pool.invokeAll(calls)) {
                statuses.add(future.get());
            }
            assertThat(statuses).allMatch(code -> code == 200 || code == 201);
            assertThat(statuses).filteredOn(code -> code == 201).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void aSignInMethodThatCannotCreateAPatientIsRefused() throws Exception {
        String[] refused = {
            token("uid-doctor")
                    .signInProvider("password")
                    .claim("email", "doc@example.com")
                    .claim("email_verified", true)
                    .build(),
            token("uid-anonymous").signInProvider("anonymous").build(),
            token("uid-custom").build(), // no firebase claim at all
            token("uid-badphone").phoneSignIn("0990000001").build(), // not E.164
            token("uid-unverified").googleSignIn("a@b.cd", false).build(),
        };
        for (String token : refused) {
            postMe(token, null)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertThat(users.count()).isZero();
    }

    @Test
    void anEmailAlreadyUsedByAnotherAccountIsA409() throws Exception {
        users.insert(User.newPatient(
                "uid-other", null, "jane@example.com", AuthProvider.GOOGLE, null, null, "1", TestClock.START));

        postMe(token("uid-g").googleSignIn("Jane@Example.com", true).build(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_EXISTS"));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void aPhoneOfAnotherUidNeverGivesAccessToThatAccount() throws Exception {
        postMe(phoneToken("uid-1"), null).andExpect(status().isCreated());

        // same number, new Firebase identity: a conflict (plan 5.14), and nothing is re-linked
        postMe(phoneToken("uid-new"), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHONE_EXISTS"))
                .andExpect(jsonPath("$.phone").doesNotExist());
        assertThat(users.findByFirebaseUid("uid-new")).isEmpty();
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void aDeletedAccountIsRefusedAndNeverDuplicatedOrRevived() throws Exception {
        deletedAccount("uid-deleted", UserRole.PATIENT, TestClock.START);

        postMe(phoneToken("uid-deleted"), null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DELETED"));

        assertThat(users.count()).isEqualTo(1);
        assertThat(users.findByFirebaseUid("uid-deleted").orElseThrow().deletedAt())
                .isNotNull();
    }

    @Test
    void noTokenIsA401() throws Exception {
        mockMvc.perform(post(ME)).andExpect(status().isUnauthorized());
    }

    @Test
    void anInvalidLocaleOrTimezoneIsA422ListingEveryField() throws Exception {
        postMe(phoneToken("uid-1"), "{\"locale\":\"de\",\"timezone\":\"Mars/Olympus\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[?(@.field=='locale')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='timezone')]").isNotEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
        assertThat(users.count()).isZero();
    }

    // --- POST: consent (plan 5.12) --------------------------------------------------------

    @Test
    void theConsentIsStoredWithTheDateOfTheServer() throws Exception {
        clock.advance(Duration.ofMinutes(3));
        postRaw(phoneToken("uid-1"), "{\"consentVersion\":\"2\",\"consentAcceptedAt\":\"2001-01-01T00:00:00Z\"}")
                .andExpect(status().isCreated());

        Document stored = mongo.getCollection("users")
                .find(new Document("firebaseUid", "uid-1"))
                .first();
        assertThat(stored.getString("consentVersion")).isEqualTo("2");
        assertThat(stored.get("consentAcceptedAt")).isEqualTo(Date.from(TestClock.START.plus(Duration.ofMinutes(3))));
    }

    @Test
    void aMissingOrInvalidConsentVersionIsA422InTheSingleFormat() throws Exception {
        String[] bodies = {
            null,
            "{}",
            "{\"locale\":\"fr\"}",
            "{\"consentVersion\":null}",
            "{\"consentVersion\":\"\"}",
            "{\"consentVersion\":\" \"}",
            "{\"consentVersion\":\"0\"}",
            "{\"consentVersion\":\"one\"}",
            "{\"consentVersion\":\"1234567\"}",
        };
        for (String body : bodies) {
            postRaw(phoneToken("uid-1"), body)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.details[0].field").value("consentVersion"))
                    .andExpect(jsonPath("$.details[0].message").isNotEmpty())
                    .andExpect(jsonPath("$.traceId").isNotEmpty());
        }
        assertThat(users.count()).isZero();
    }

    @Test
    void theConsentOfAnExistingAccountIsNotRewritten() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null).andExpect(status().isCreated());

        clock.advance(Duration.ofDays(1));
        postRaw(phoneToken("uid-1"), "{\"consentVersion\":\"2\"}").andExpect(status().isOk()); // a fresh token

        User stored = users.findByFirebaseUid("uid-1").orElseThrow();
        assertThat(stored.consentVersion()).isEqualTo("1");
        assertThat(stored.consentAcceptedAt()).isEqualTo(TestClock.START);
    }

    // --- GET ------------------------------------------------------------------------------

    @Test
    void getReturnsTheAccountOfTheToken() throws Exception {
        postMe(phoneToken("uid-1"), null);
        postMe(token("uid-2").phoneSignIn("+243990000002").build(), null).andExpect(status().isCreated());

        mockMvc.perform(get(ME).header("Authorization", bearer(phoneToken("uid-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+243990000001"))
                .andExpect(jsonPath("$.role").value("PATIENT"));
    }

    @Test
    void getWithoutAnAccountIsA403() throws Exception {
        mockMvc.perform(get(ME).header("Authorization", bearer(phoneToken("uid-new"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void getOnADeletedAccountIsToldApartFromAMissingOne() throws Exception {
        deletedAccount("uid-deleted", UserRole.PATIENT, TestClock.START);

        mockMvc.perform(get(ME).header("Authorization", bearer(phoneToken("uid-deleted"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DELETED"));
        mockMvc.perform(get(ME).header("Authorization", bearer(phoneToken("uid-never-seen"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    // --- PATCH ----------------------------------------------------------------------------

    @Test
    void aNameCompletesTheProfileAndMovesUpdatedAt() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        clock.advance(Duration.ofMinutes(5));
        patchMe(token, "{\"displayName\":\"  Jane Doe  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Jane Doe"))
                .andExpect(jsonPath("$.profileCompleted").value(true))
                .andExpect(jsonPath("$.createdAt").value("2026-12-11T10:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-12-11T10:05:00Z"));
    }

    @Test
    void onlyTheFieldsThatAreSentChange() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, "{\"timezone\":\"Africa/Lubumbashi\"}");
        patchMe(token, "{\"displayName\":\"Jane\"}");

        patchMe(token, "{\"locale\":\"en\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("en"))
                .andExpect(jsonPath("$.displayName").value("Jane"))
                .andExpect(jsonPath("$.timezone").value("Africa/Lubumbashi"));
        assertThat(mongo.getCollection("users")
                        .find(new Document("firebaseUid", "uid-1"))
                        .first()
                        .getString("locale"))
                .isEqualTo("en");

        patchMe(token, "{\"timezone\":\"Africa/Kinshasa\",\"displayName\":\"Jane D\"}")
                .andExpect(jsonPath("$.timezone").value("Africa/Kinshasa"))
                .andExpect(jsonPath("$.displayName").value("Jane D"))
                .andExpect(jsonPath("$.locale").value("en"));
    }

    @Test
    void theLimitsOfTheNameAreTwoAndSixtyCharacters() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        patchMe(token, "{\"displayName\":\"Jo\"}").andExpect(status().isOk());
        patchMe(token, "{\"displayName\":\"" + "a".repeat(60) + "\"}").andExpect(status().isOk());
        for (String bad : new String[] {"J", "   ", "", "a".repeat(61)}) {
            patchMe(token, "{\"displayName\":\"" + bad + "\"}")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.details[0].field").value("displayName"));
        }
    }

    @Test
    void everyInvalidFieldIsListedInDetails() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        patchMe(token, "{\"displayName\":\"J\",\"locale\":\"de\",\"timezone\":\"+01:00\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.details.length()").value(3))
                .andExpect(jsonPath("$.details[?(@.field=='displayName')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='locale')]").isNotEmpty())
                .andExpect(jsonPath("$.details[?(@.field=='timezone')]").isNotEmpty());
        assertThat(users.findByFirebaseUid("uid-1").orElseThrow().displayName()).isNull();
    }

    @Test
    void anEmptyBodyIsA422() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        patchMe(token, "{}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("body"));
    }

    @Test
    void theRoleThePhoneTheEmailAndTheFlagCannotBeWritten() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        patchMe(
                        token,
                        "{\"displayName\":\"Jane\",\"role\":\"ADMIN\",\"phone\":\"+1\",\"email\":\"a@b.cd\","
                                + "\"profileCompleted\":false,\"deletedAt\":\"2026-01-01T00:00:00Z\",\"photoUrl\":\"https://x.y/z.png\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.phone").value("+243990000001"))
                .andExpect(jsonPath("$.email").isEmpty())
                .andExpect(jsonPath("$.photoUrl").isEmpty())
                .andExpect(jsonPath("$.profileCompleted").value(true));
        assertThat(users.findByFirebaseUid("uid-1").orElseThrow().deletedAt()).isNull();
    }

    @Test
    void patchOnlyTouchesTheAccountOfTheToken() throws Exception {
        postMe(phoneToken("uid-1"), null);
        postMe(token("uid-2").phoneSignIn("+243990000002").build(), null);

        patchMe(phoneToken("uid-1"), "{\"displayName\":\"Jane\"}").andExpect(status().isOk());

        assertThat(users.findByFirebaseUid("uid-2").orElseThrow().displayName()).isNull();
    }

    @Test
    void patchOnADeletedAccountOrWithoutAccountIsA403() throws Exception {
        deletedAccount("uid-deleted", UserRole.PATIENT, TestClock.START);

        patchMe(phoneToken("uid-deleted"), "{\"displayName\":\"Jane\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DELETED"));
        patchMe(phoneToken("uid-new"), "{\"displayName\":\"Jane\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertThat(users.findByFirebaseUid("uid-deleted").orElseThrow().displayName())
                .isNull();
    }

    @Test
    void brokenJsonIsA400() throws Exception {
        String token = phoneToken("uid-1");
        postMe(token, null);

        patchMe(token, "{not json").andExpect(status().isBadRequest());
    }

    private static String jsonId(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"([0-9a-f]{24})\".*", "$1");
    }
}
