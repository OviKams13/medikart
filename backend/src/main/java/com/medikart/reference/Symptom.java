package com.medikart.reference;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Symptom reference data (ERD E4, collection {@code symptoms}), with its association to the
 * specialties (E5) embedded as {@code specialtyCodes}. Indexes come from the migrations {@code
 * _0003} and {@code _0006}.
 *
 * @param id internal identifier (ObjectId), {@code null} before the first save
 * @param code stable business key, UPPER_SNAKE_CASE
 * @param label French and English label
 * @param emoji one emoji shown in the chip, may be null
 * @param specialtyCodes codes of the related specialties (each one exists in {@code specialties})
 * @param isActive hidden from the apps when false
 * @param sortOrder chip order
 */
@Document(Symptom.COLLECTION)
public record Symptom(
        @Id String id,
        String code,
        LocalizedLabel label,
        String emoji,
        List<String> specialtyCodes,
        boolean isActive,
        int sortOrder) {

    public static final String COLLECTION = "symptoms";

    public Symptom {
        specialtyCodes = specialtyCodes == null ? List.of() : List.copyOf(specialtyCodes);
    }
}
