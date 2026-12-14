package com.medikart.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.mock.env.MockEnvironment;

/** The Firebase project id comes from the configuration, one value per environment (plan 5.4). */
class FirebasePropertiesTests {

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(FirebaseProperties.class)
    static class Config {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(Config.class);

    @Test
    void theIssuerIsBuiltFromTheProjectId() {
        runner.withPropertyValues("medikart.firebase.project-id=medikart-staging")
                .run(context -> {
                    FirebaseProperties properties = context.getBean(FirebaseProperties.class);
                    assertThat(properties.projectId()).isEqualTo("medikart-staging");
                    assertThat(properties.issuer()).isEqualTo("https://securetoken.google.com/medikart-staging");
                });
    }

    @Test
    void theKeysAreGooglesByDefault() {
        runner.withPropertyValues("medikart.firebase.project-id=medikart-dev")
                .run(
                        context -> assertThat(context.getBean(FirebaseProperties.class)
                                        .jwkSetUri())
                                .isEqualTo(
                                        "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
    }

    @Test
    void theServerDoesNotStartWithoutAProjectId() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void theServerDoesNotStartWithAnInvalidProjectId() {
        runner.withPropertyValues("medikart.firebase.project-id=Not A Project")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void theDefaultConfigurationIsTheDevProject() throws IOException {
        assertThat(projectIdOfApplicationProperties(new MockEnvironment())).isEqualTo("medikart-dev");
    }

    @Test
    void theVariableOfStagingAndProdReplacesTheDevProject() throws IOException {
        // the same name works as an environment variable and as a line of backend/.env
        MockEnvironment environment =
                new MockEnvironment().withProperty("MEDIKART_FIREBASE_PROJECTID", "other-project");

        assertThat(projectIdOfApplicationProperties(environment)).isEqualTo("other-project");
    }

    private static String projectIdOfApplicationProperties(MockEnvironment environment) throws IOException {
        var properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));
        return environment.resolveRequiredPlaceholders(properties.getProperty("medikart.firebase.project-id"));
    }
}
