package com.medikart.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Where the Firebase ID tokens come from (plan 5.4), read from {@code medikart.firebase.*}:
 * {@code application.properties}, {@code backend/.env} or environment variables
 * ({@code MEDIKART_FIREBASE_PROJECTID}). Nothing is written in the code: each environment has its
 * own Firebase project. A missing or wrong value stops the startup, so the server never runs
 * without checking who the token was issued for.
 *
 * @param projectId id of the Firebase project of this environment (not a secret): the audience
 *     of every token, and the end of its issuer {@code https://securetoken.google.com/<id>}
 * @param jwkSetUri Google's public keys that sign Firebase ID tokens; only tests change it
 */
@Validated
@ConfigurationProperties("medikart.firebase")
record FirebaseProperties(
        @NotBlank @Pattern(regexp = "[a-z][a-z0-9-]*[a-z0-9]", message = "must be a Firebase project id")
        String projectId,

        @NotBlank
        @DefaultValue("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com")
        String jwkSetUri) {

    /** The {@code iss} claim of the tokens of this project. */
    String issuer() {
        return FirebaseTokenValidators.ISSUER_PREFIX + projectId;
    }
}
