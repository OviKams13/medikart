package com.medikart.user;

import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * What a verified Firebase ID token says about the person (plan 5.6): the Firebase uid and the
 * identity facts that Firebase itself checked. The signature and the claims were verified by
 * {@code security.FirebaseTokenValidators} before this class sees them.
 *
 * <p>Nothing here comes from the client's request body, so a client cannot choose its own phone
 * number or email. The role is deliberately absent: it never comes from the token.
 *
 * @param uid Firebase uid ({@code sub})
 * @param signInProvider how the person signed in, or {@code null} for a method the app does not use
 *     (anonymous, custom token, another provider)
 * @param phone E.164 number of a phone sign-in, {@code null} otherwise
 * @param email email of the token in lowercase, only when Firebase says it is verified
 */
record FirebaseIdentity(String uid, AuthProvider signInProvider, String phone, String email) {

    /** E.164: {@code +}, a country code that does not start with 0, 7 to 15 digits in total. */
    private static final Pattern E164 = Pattern.compile("\\+[1-9]\\d{6,14}");

    static FirebaseIdentity from(Jwt jwt) {
        return new FirebaseIdentity(
                jwt.getSubject(),
                signInProvider(jwt),
                phoneOf(jwt.getClaimAsString("phone_number")),
                verifiedEmailOf(jwt));
    }

    private static AuthProvider signInProvider(Jwt jwt) {
        Map<String, Object> firebase = jwt.getClaimAsMap("firebase");
        Object provider = firebase == null ? null : firebase.get("sign_in_provider");
        if (provider instanceof String value) {
            for (AuthProvider known : AuthProvider.values()) {
                if (known.value().equals(value)) {
                    return known;
                }
            }
        }
        return null;
    }

    private static String phoneOf(String claim) {
        return claim != null && E164.matcher(claim).matches() ? claim : null;
    }

    /**
     * Lowercase, as the ERD requires (the unique index is case-sensitive). An email that Firebase
     * did not verify is ignored: anyone could otherwise take an address that is not theirs.
     */
    private static String verifiedEmailOf(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email == null || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"))) {
            return null;
        }
        String lower = email.strip().toLowerCase(java.util.Locale.ROOT);
        return lower.isEmpty() ? null : lower;
    }
}
