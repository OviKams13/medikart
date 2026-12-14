package com.medikart.testsupport;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Firebase ID tokens for the tests, signed with a local key (plan 5.4). By default a token is what
 * Firebase would issue to someone who signed in a minute ago, relative to the test clock; each
 * method breaks or changes one thing.
 */
public final class TestTokens {

    /** The Firebase project of the tests ({@code medikart.firebase.project-id}). */
    public static final String PROJECT_ID = "medikart-test";

    public static final String ISSUER = "https://securetoken.google.com/" + PROJECT_ID;

    private final Clock clock;
    private final Map<String, Object> claims = new LinkedHashMap<>();
    private RSAKey signingKey = FirebaseJwks.SIGNING_KEY;
    private String keyId = FirebaseJwks.KEY_ID;

    private TestTokens(Clock clock, String uid) {
        this.clock = clock;
        Instant now = clock.instant();
        claims.put("iss", ISSUER);
        claims.put("aud", PROJECT_ID);
        claims.put("auth_time", now.minus(Duration.ofMinutes(1)).getEpochSecond());
        claims.put("user_id", uid);
        claims.put("sub", uid);
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", now.plus(Duration.ofHours(1)).getEpochSecond());
    }

    /** A valid token of {@code uid}, with no sign-in method yet: add {@link #phoneSignIn} or {@link #googleSignIn}. */
    public static TestTokens forUid(Clock clock, String uid) {
        return new TestTokens(clock, uid);
    }

    public TestTokens phoneSignIn(String phoneNumber) {
        claims.put("phone_number", phoneNumber);
        return signInProvider("phone");
    }

    public TestTokens googleSignIn(String email, boolean verified) {
        claims.put("email", email);
        claims.put("email_verified", verified);
        claims.put("name", "Name From Google");
        return signInProvider("google.com");
    }

    public TestTokens signInProvider(String provider) {
        claims.put("firebase", Map.of("identities", Map.of(), "sign_in_provider", provider));
        return this;
    }

    public TestTokens claim(String name, Object value) {
        claims.put(name, value);
        return this;
    }

    public TestTokens without(String name) {
        claims.remove(name);
        return this;
    }

    public TestTokens expiresAt(Instant instant) {
        return claim("exp", instant.getEpochSecond());
    }

    public TestTokens authTime(Instant instant) {
        return claim("auth_time", instant.getEpochSecond());
    }

    public TestTokens signedWith(RSAKey key, String kid) {
        this.signingKey = key;
        this.keyId = kid;
        return this;
    }

    /** The signed token, ready for {@code Authorization: Bearer}. */
    public String build() {
        try {
            JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .keyID(keyId)
                    .type(JOSEObjectType.JWT)
                    .build();
            SignedJWT jwt = new SignedJWT(header, claimsSet());
            jwt.sign(new RSASSASigner(signingKey));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code "alg": "none"}: no signature at all. */
    public String buildUnsigned() {
        return new PlainJWT(claimsSet()).serialize();
    }

    /** Signed with HMAC (HS256) using the public key as the secret, the classic algorithm-confusion forgery. */
    public String buildWithHmac() {
        try {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.HS256).keyID(keyId).build(), claimsSet());
            jwt.sign(new MACSigner(
                    FirebaseJwks.SIGNING_KEY.toPublicJWK().toJSONString().getBytes()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public Clock clock() {
        return clock;
    }

    private JWTClaimsSet claimsSet() {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder();
        claims.forEach(builder::claim);
        return builder.build();
    }
}
