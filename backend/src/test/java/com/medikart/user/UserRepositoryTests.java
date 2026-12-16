package com.medikart.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medikart.TestcontainersConfiguration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * The USER document (ERD E1) and its repository on a real MongoDB, with the indexes of the
 * migration (plan 5.3): storage format, defaults and the uniqueness rules.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserRepositoryTests {

    private static final Instant NOW = Instant.parse("2026-12-07T10:15:30.123Z");

    @Autowired
    private UserRepository users;

    @Autowired
    private MongoTemplate mongoTemplate;

    // deleteAll, never drop: dropping the collection would also drop the migration's indexes
    @BeforeEach
    @AfterEach
    void clear() {
        users.deleteAll();
    }

    @Test
    void aNewPatientHasTheErdDefaults() {
        User saved = users.insert(User.newPatient("uid-1", NOW));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.role()).isEqualTo(UserRole.PATIENT);
        assertThat(saved.locale()).isEqualTo(UserLocale.FR);
        assertThat(saved.authProviders()).isEmpty();
        assertThat(saved.deviceTokens()).isEmpty();
        assertThat(saved.profileCompleted()).isFalse();
        assertThat(saved.createdAt()).isEqualTo(NOW);
        assertThat(saved.updatedAt()).isEqualTo(NOW);
        assertThat(saved.deletedAt()).isNull();
    }

    @Test
    void storesEachFieldWithItsErdTypeAndValue() {
        User saved = users.insert(fullUser("uid-1", "+243990000001", "jane@example.com"));

        Document raw = mongoTemplate.findById(saved.id(), Document.class, "users");

        assertThat(raw.get("_id")).isInstanceOf(org.bson.types.ObjectId.class);
        assertThat(raw.getString("firebaseUid")).isEqualTo("uid-1");
        assertThat(raw.getString("role")).isEqualTo("PATIENT");
        assertThat(raw.getList("authProviders", String.class)).containsExactly("phone", "google.com");
        assertThat(raw.getString("locale")).isEqualTo("en");
        assertThat(raw.getBoolean("profileCompleted")).isTrue();
        assertThat(raw.get("createdAt")).isInstanceOf(Date.class);
        assertThat(raw.getDate("updatedAt").toInstant()).isEqualTo(NOW);
        Document token = raw.getList("deviceTokens", Document.class).getFirst();
        assertThat(token.getString("platform")).isEqualTo("ANDROID");
        assertThat(token.get("updatedAt")).isInstanceOf(Date.class);
        // null fields are not written: no phone/email keys for such accounts, no deletedAt
        assertThat(raw).doesNotContainKey("deletedAt");
    }

    @Test
    void readsBackExactlyWhatWasWritten() {
        User saved = users.insert(fullUser("uid-1", "+243990000001", "jane@example.com"));

        assertThat(users.findById(saved.id())).contains(saved);
    }

    @Test
    void findsAnAccountByItsFirebaseUid() {
        User saved = users.insert(User.newPatient("uid-1", NOW));
        users.insert(User.newPatient("uid-2", NOW));

        assertThat(users.findByFirebaseUid("uid-1")).contains(saved);
        assertThat(users.findByFirebaseUid("unknown")).isEmpty();
    }

    @Test
    void refusesASecondAccountForTheSameFirebaseUid() {
        users.insert(User.newPatient("uid-1", NOW));

        assertThatThrownBy(() -> users.insert(User.newPatient("uid-1", NOW))).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesTheSamePhoneNumberTwice() {
        users.insert(fullUser("uid-1", "+243990000001", null));

        assertThatThrownBy(() -> users.insert(fullUser("uid-2", "+243990000001", null)))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void refusesTheSameEmailTwice() {
        users.insert(fullUser("uid-1", null, "jane@example.com"));

        assertThatThrownBy(() -> users.insert(fullUser("uid-2", null, "jane@example.com")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void acceptsManyAccountsWithoutPhoneOrEmail() {
        users.insert(User.newPatient("uid-1", NOW));
        users.insert(User.newPatient("uid-2", NOW));
        users.insert(User.newPatient("uid-3", NOW));

        assertThat(users.count()).isEqualTo(3);
    }

    /** Account deletion (ERD §8) erases phone and email: explicit nulls must not collide either. */
    @Test
    void acceptsManyAccountsWhosePhoneAndEmailWereErasedToNull() {
        for (String uid : List.of("uid-1", "uid-2")) {
            mongoTemplate.insert(
                    new Document("firebaseUid", uid)
                            .append("role", "PATIENT")
                            .append("phone", null)
                            .append("email", null),
                    "users");
        }

        assertThat(users.count()).isEqualTo(2);
    }

    private static User fullUser(String firebaseUid, String phone, String email) {
        return new User(
                null,
                firebaseUid,
                UserRole.PATIENT,
                phone,
                email,
                "Jane Doe",
                "https://example.com/photo.png",
                List.of(AuthProvider.PHONE, AuthProvider.GOOGLE),
                UserLocale.EN,
                "Africa/Lubumbashi",
                true,
                List.of(new DeviceToken("fcm-token-1", Platform.ANDROID, "0.1.0", NOW)),
                NOW,
                NOW,
                null,
                "1",
                NOW);
    }
}
