package com.medikart.user;

import java.util.Arrays;

/**
 * Login method of an account (ERD enum {@code AuthProvider}). The stored value is Firebase's
 * provider id ({@code phone}, {@code google.com}, ...), which a Java constant name cannot hold:
 * see {@link UserMongoConverters}.
 */
public enum AuthProvider {
    PHONE("phone"),
    GOOGLE("google.com"),
    PASSWORD("password"),
    /** V2 (ERD): declared so that a stored value never fails to read. */
    APPLE("apple.com");

    private final String value;

    AuthProvider(String value) {
        this.value = value;
    }

    /** The value stored in MongoDB, equal to the Firebase provider id. */
    public String value() {
        return value;
    }

    /** @throws IllegalArgumentException for an unknown value */
    public static AuthProvider fromValue(String value) {
        return Arrays.stream(values())
                .filter(provider -> provider.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown auth provider: " + value));
    }
}
