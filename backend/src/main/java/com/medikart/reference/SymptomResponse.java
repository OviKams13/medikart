package com.medikart.reference;

import com.medikart.common.i18n.ApiLanguage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * A symptom as the apps see it (report §10.2 {@code GET /symptoms}): one filter chip.
 *
 * @param code stable business key, the value of the {@code symptom} filter of {@code /doctors}
 * @param label translated label
 * @param emoji emoji of the chip, null if none
 * @param specialtyCodes related specialties
 */
public record SymptomResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String label,
        @Schema(nullable = true) String emoji,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> specialtyCodes) {

    static SymptomResponse of(Symptom symptom, ApiLanguage language) {
        return new SymptomResponse(
                symptom.code(), symptom.label().in(language), symptom.emoji(), symptom.specialtyCodes());
    }
}
