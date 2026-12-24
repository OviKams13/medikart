package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;

/** The specialty of a doctor, with its label already translated. */
public record SpecialtyRef(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String label) {}
