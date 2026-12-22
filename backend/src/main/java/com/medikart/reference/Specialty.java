package com.medikart.reference;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Specialty reference data (ERD E3, collection {@code specialties}). The unique index on {@code
 * code} comes from the migration {@code _0003}, never from this class.
 *
 * @param id internal identifier (ObjectId), {@code null} before the first save
 * @param code stable business key, UPPER_SNAKE_CASE
 * @param label French and English label
 * @param icon UI icon name, may be null
 * @param isActive hidden from the apps when false
 * @param sortOrder display order
 */
@Document(Specialty.COLLECTION)
public record Specialty(
        @Id String id, String code, LocalizedLabel label, String icon, boolean isActive, int sortOrder) {

    public static final String COLLECTION = "specialties";
}
