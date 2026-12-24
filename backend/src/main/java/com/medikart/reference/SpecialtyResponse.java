package com.medikart.reference;

import com.medikart.common.i18n.ApiLanguage;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A specialty as the apps see it (report §10.2 {@code GET /specialties}). The label is already in
 * the language of the {@code Accept-Language} header.
 *
 * @param code stable business key
 * @param label translated label
 * @param icon icon identifier, null if none
 */
public record SpecialtyResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String label,
        @Schema(nullable = true) String icon) {

    static SpecialtyResponse of(Specialty specialty, ApiLanguage language) {
        return new SpecialtyResponse(specialty.code(), specialty.label().in(language), specialty.icon());
    }
}
