package com.medikart.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

/**
 * Optional body of {@code POST /users/me}: what only the device knows when the account is created
 * (ERD E1). The identity (phone or email) comes from the token, never from here. Ignored when the
 * account already exists.
 *
 * @param locale language of the phone on first launch; {@code fr} when absent
 * @param timezone IANA timezone of the device
 */
public record CreateUserRequest(
        @Schema(
                allowableValues = {"fr", "en"},
                example = "fr")
        @Pattern(regexp = "fr|en", message = "must be fr or en")
        String locale,

        @Schema(example = "Africa/Lubumbashi") @IanaTimeZone String timezone) {}
