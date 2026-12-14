package com.medikart.user;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * The account of the caller, as the app sees it (ERD E1). The Firebase uid, the device tokens and
 * the deletion date are not part of it.
 *
 * @param id ObjectId as a string
 * @param role set by the server only
 * @param phone E.164, null for an account without a phone
 * @param email lowercase, null for an account without an email
 * @param displayName 2 to 60 characters, null until the profile is completed
 * @param photoUrl https URL, null without a photo
 * @param authProviders login methods of the account
 * @param locale interface and push language
 * @param timezone IANA timezone of the device, null if never sent
 * @param profileCompleted false until the person has given a name (it sends the app to the profile screen)
 * @param createdAt creation, UTC instant
 * @param updatedAt last modification, UTC instant
 */
public record UserResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UserRole role,
        @Schema(nullable = true, example = "+243990000001") String phone,
        @Schema(nullable = true) String email,
        @Schema(nullable = true) String displayName,
        @Schema(nullable = true) String photoUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AuthProvider> authProviders,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UserLocale locale,
        @Schema(nullable = true) String timezone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean profileCompleted,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt) {

    static UserResponse of(User user) {
        return new UserResponse(
                user.id(),
                user.role(),
                user.phone(),
                user.email(),
                user.displayName(),
                user.photoUrl(),
                user.authProviders(),
                user.locale(),
                user.timezone(),
                user.profileCompleted(),
                user.createdAt(),
                user.updatedAt());
    }
}
