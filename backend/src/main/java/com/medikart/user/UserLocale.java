package com.medikart.user;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/**
 * Interface and push language of an account (ERD enum {@code Locale}). Named {@code UserLocale}
 * to avoid a clash with {@link java.util.Locale}. Stored as {@code fr} or {@code en}: see {@link
 * UserMongoConverters}.
 */
public enum UserLocale {
    FR("fr"),
    EN("en");

    private final String value;

    UserLocale(String value) {
        this.value = value;
    }

    /** The value stored in MongoDB and sent in JSON. */
    @JsonValue
    public String value() {
        return value;
    }

    /** @throws IllegalArgumentException for an unknown value */
    public static UserLocale fromValue(String value) {
        return Arrays.stream(values())
                .filter(locale -> locale.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown locale: " + value));
    }
}
