package com.medikart.clinic;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * An establishment where doctors work (ERD E6, collection {@code clinics}). The {@code name}
 * index comes from the migration {@code _0006}.
 *
 * @param id internal identifier (ObjectId), {@code null} before the first save
 * @param name 2–120 characters
 * @param address may be null
 * @param phone E.164, may be null
 * @param timezone IANA timezone, default timezone of the attached doctors
 * @param isActive false hides the clinic (deactivation only, never deletion)
 * @param createdAt creation
 * @param updatedAt last modification
 */
@Document(Clinic.COLLECTION)
public record Clinic(
        @Id String id,
        String name,
        Address address,
        String phone,
        String timezone,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt) {

    public static final String COLLECTION = "clinics";
    public static final String DEFAULT_TIMEZONE = "Africa/Lubumbashi";

    public Clinic {
        timezone = timezone == null || timezone.isBlank() ? DEFAULT_TIMEZONE : timezone;
    }

    /** A new active clinic with the ERD defaults. */
    public static Clinic create(String name, Address address, String phone, Instant now) {
        return new Clinic(null, name, address, phone, DEFAULT_TIMEZONE, true, now, now);
    }
}
