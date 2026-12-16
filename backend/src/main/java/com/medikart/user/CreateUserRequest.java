package com.medikart.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Body of {@code POST /users/me}: what only the device knows when the account is created (ERD E1).
 * The identity (phone or email) comes from the token, never from here. It is always validated, and
 * ignored when the account already exists.
 *
 * @param locale language of the phone on first launch; {@code fr} when absent
 * @param timezone IANA timezone of the device
 * @param consentVersion version of the consent text the patient accepted on the device; the time of
 *     the record is the server's, never sent by the client
 */
public record CreateUserRequest(
        @Schema(
                allowableValues = {"fr", "en"},
                example = "fr")
        @Pattern(regexp = "fr|en", message = "must be fr or en")
        String locale,

        @Schema(example = "Africa/Lubumbashi") @IanaTimeZone String timezone,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
        @NotNull(message = "is required")
        @Pattern(regexp = "[1-9][0-9]{0,5}", message = "must be a positive whole number")
        String consentVersion) {}
