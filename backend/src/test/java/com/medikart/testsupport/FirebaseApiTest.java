package com.medikart.testsupport;

import com.medikart.TestcontainersConfiguration;
import com.medikart.user.User;
import com.medikart.user.UserLocale;
import com.medikart.user.UserRepository;
import com.medikart.user.UserRole;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base of the tests that call the API with a Firebase token (plan 5.4 to 5.6): the whole
 * application on a real MongoDB, security filters on, the project id {@link TestTokens#PROJECT_ID}
 * and Google's keys replaced by {@link FirebaseJwks} (no call to Google). The server clock is a
 * {@link TestClock}, which every test starts at {@link TestClock#START}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, FirebaseApiTest.ClockConfig.class})
public abstract class FirebaseApiTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfig {

        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected TestClock clock;

    @Autowired
    protected UserRepository users;

    @DynamicPropertySource
    static void firebase(DynamicPropertyRegistry registry) {
        registry.add("medikart.firebase.project-id", () -> TestTokens.PROJECT_ID);
        registry.add("medikart.firebase.jwk-set-uri", FirebaseJwks::uri);
    }

    // deleteAll, never drop: dropping the collection would also drop the migration's indexes
    @BeforeEach
    @AfterEach
    void resetState() {
        clock.reset();
        users.deleteAll();
    }

    protected TestTokens token(String uid) {
        return TestTokens.forUid(clock, uid);
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    /** An account in the database, as the login would have created it (deletedAt null). */
    protected User account(String uid, UserRole role) {
        return users.insert(new User(
                null,
                uid,
                role,
                null,
                null,
                null,
                null,
                List.of(),
                UserLocale.FR,
                null,
                false,
                List.of(),
                TestClock.START,
                TestClock.START,
                null,
                null,
                null));
    }

    /** A deleted account (ERD §8): deletedAt set. */
    protected User deletedAccount(String uid, UserRole role, Instant deletedAt) {
        User user = account(uid, role);
        return users.save(new User(
                user.id(),
                uid,
                role,
                null,
                null,
                null,
                null,
                List.of(),
                UserLocale.FR,
                null,
                false,
                List.of(),
                user.createdAt(),
                user.updatedAt(),
                deletedAt,
                null,
                null));
    }
}
