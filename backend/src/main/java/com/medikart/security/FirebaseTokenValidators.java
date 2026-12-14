package com.medikart.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.util.StringUtils;

/**
 * The checks that Firebase documents for an ID token, once the signature is verified (plan 5.4):
 * {@code exp} present and in the future, {@code iss} = {@code https://securetoken.google.com/<projectId>},
 * {@code aud} = the project id, {@code sub} not empty (it is the Firebase uid), {@code iat} and
 * {@code auth_time} in the past. All of them use the server {@link Clock}, so tests can move time.
 */
final class FirebaseTokenValidators {

    static final String ISSUER_PREFIX = "https://securetoken.google.com/";

    /** Tolerated difference between Google's clock and ours (Spring Security's default). */
    static final Duration CLOCK_SKEW = Duration.ofSeconds(60);

    /** A Firebase uid is at most 128 characters. */
    private static final int MAX_SUBJECT_LENGTH = 128;

    private FirebaseTokenValidators() {}

    static OAuth2TokenValidator<Jwt> create(FirebaseProperties properties, Clock clock) {
        JwtTimestampValidator timestamp = new JwtTimestampValidator(CLOCK_SKEW);
        timestamp.setClock(clock);
        return new DelegatingOAuth2TokenValidator<>(
                expiryIsPresent(),
                timestamp,
                new JwtIssuerValidator(properties.issuer()),
                audienceIs(properties.projectId()),
                subjectIsNotEmpty(),
                issuedAtIsInThePast(clock),
                authTimeIsInThePast(clock));
    }

    /** {@link JwtTimestampValidator} accepts a token without {@code exp}; a Firebase token always has one. */
    private static OAuth2TokenValidator<Jwt> expiryIsPresent() {
        return jwt -> jwt.getExpiresAt() != null ? ok() : failure("The token has no expiry (exp)");
    }

    private static OAuth2TokenValidator<Jwt> audienceIs(String projectId) {
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(projectId)
                ? ok()
                : failure("The token was not issued for this Firebase project (aud)");
    }

    private static OAuth2TokenValidator<Jwt> subjectIsNotEmpty() {
        return jwt -> {
            String subject = jwt.getSubject();
            return StringUtils.hasText(subject) && subject.length() <= MAX_SUBJECT_LENGTH
                    ? ok()
                    : failure("The token has no valid subject (sub)");
        };
    }

    private static OAuth2TokenValidator<Jwt> issuedAtIsInThePast(Clock clock) {
        return jwt -> jwt.getIssuedAt() != null
                        && !jwt.getIssuedAt().isAfter(clock.instant().plus(CLOCK_SKEW))
                ? ok()
                : failure("The token has no issue time (iat) or one in the future");
    }

    private static OAuth2TokenValidator<Jwt> authTimeIsInThePast(Clock clock) {
        return jwt -> {
            Instant authTime;
            try {
                authTime = jwt.getClaimAsInstant("auth_time");
            } catch (RuntimeException unreadable) {
                return failure("The token has an unreadable authentication time (auth_time)");
            }
            if (authTime == null) {
                return failure("The token has no authentication time (auth_time)");
            }
            return authTime.isAfter(clock.instant().plus(CLOCK_SKEW))
                    ? failure("The authentication time (auth_time) is in the future")
                    : ok();
        };
    }

    private static OAuth2TokenValidatorResult ok() {
        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult failure(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
    }
}
