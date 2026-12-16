package com.medikart.user;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Login account of a patient, doctor or administrator (ERD E1, collection {@code users}).
 *
 * <p>Indexes are created by the migration {@code _0002__UsersCollection}, never from this class
 * (automatic index creation is off). A {@code null} field is not written to MongoDB, so an
 * account without phone or email stays out of the unique "if present" indexes.
 *
 * @param id internal identifier (ObjectId), {@code null} before the first save
 * @param firebaseUid Firebase identity, unique
 * @param role set only by the server
 * @param phone E.164, unique if present
 * @param email lowercase, unique if present
 * @param displayName 2–60 characters, may be null
 * @param photoUrl https URL, may be null
 * @param authProviders login methods
 * @param locale interface and push language
 * @param timezone IANA timezone of the device, may be null
 * @param profileCompleted false until the profile completion screen is done
 * @param deviceTokens push tokens (ERD E2)
 * @param createdAt creation
 * @param updatedAt last modification
 * @param deletedAt logical deletion, null while the account exists
 * @param consentVersion version of the consent text the patient accepted, null for an account created
 *     without one (a doctor, an administrator, or before this field existed)
 * @param consentAcceptedAt when the server recorded that consent (server clock), null with no version
 */
@Document(User.COLLECTION)
public record User(
        @Id String id,
        String firebaseUid,
        UserRole role,
        String phone,
        String email,
        String displayName,
        String photoUrl,
        List<AuthProvider> authProviders,
        UserLocale locale,
        String timezone,
        boolean profileCompleted,
        List<DeviceToken> deviceTokens,
        Instant createdAt,
        Instant updatedAt,
        Instant deletedAt,
        String consentVersion,
        Instant consentAcceptedAt) {

    public static final String COLLECTION = "users";

    public User {
        authProviders = authProviders == null ? List.of() : List.copyOf(authProviders);
        deviceTokens = deviceTokens == null ? List.of() : List.copyOf(deviceTokens);
    }

    /**
     * A new patient account with the ERD defaults: role PATIENT, no login method yet, French,
     * profile not completed, no device token.
     */
    public static User newPatient(String firebaseUid, Instant now) {
        return new User(
                null,
                firebaseUid,
                UserRole.PATIENT,
                null,
                null,
                null,
                null,
                List.of(),
                UserLocale.FR,
                null,
                false,
                List.of(),
                now,
                now,
                null,
                null,
                null);
    }

    /**
     * The patient account created on the first login (plan 5.6): the defaults above, plus what the
     * verified token and the device say about the person.
     *
     * @param phone E.164 number of a phone sign-in, or {@code null}
     * @param email verified email in lowercase, or {@code null}
     * @param provider how the person signed in
     * @param locale language of the phone, {@code null} for French
     * @param timezone IANA timezone of the device, or {@code null}
     * @param consentVersion version of the consent the person accepted
     * @param now the server's time: creation, and when the consent was recorded
     */
    public static User newPatient(
            String firebaseUid,
            String phone,
            String email,
            AuthProvider provider,
            UserLocale locale,
            String timezone,
            String consentVersion,
            Instant now) {
        return new User(
                null,
                firebaseUid,
                UserRole.PATIENT,
                phone,
                email,
                null,
                null,
                List.of(provider),
                locale == null ? UserLocale.FR : locale,
                timezone,
                false,
                List.of(),
                now,
                now,
                null,
                consentVersion,
                now);
    }
}
