package com.medikart.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /users/me} (report §10.2: name, language, timezone). Only the fields that
 * are sent change; at least one is required. There is no field for the role, the phone, the email
 * or {@code profileCompleted}: a client cannot write them (ERD RI-22), and any such property in
 * the body is ignored.
 *
 * @param displayName 2 to 60 characters once leading and trailing spaces are removed
 * @param locale {@code fr} or {@code en}
 * @param timezone IANA timezone
 */
public record UpdateUserRequest(
        @Schema(example = "Jane Doe") @Size(min = 2, max = 60, message = "must be between 2 and 60 characters")
        String displayName,

        @Schema(
                allowableValues = {"fr", "en"},
                example = "en")
        @Pattern(regexp = "fr|en", message = "must be fr or en")
        String locale,

        @Schema(example = "Africa/Kinshasa") @IanaTimeZone String timezone) {

    public UpdateUserRequest {
        displayName = displayName == null ? null : displayName.strip();
    }

    boolean isEmpty() {
        return displayName == null && locale == null && timezone == null;
    }
}
