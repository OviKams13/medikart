package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A doctor's profile ({@code GET /doctors/{id}}, EF-12). Never contains the account, the search
 * fields or the administration flags.
 */
public record DoctorProfileResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String fullName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) SpecialtyRef specialty,
        @Schema(nullable = true) ClinicResponse clinic,
        @Schema(nullable = true) String photoUrl,
        @Schema(nullable = true) String about,
        @Schema(nullable = true) Integer yearsExperience,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Money fee,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String timezone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int slotDurationMin,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int patientsCount,
        @Schema(nullable = true) Double ratingAvg,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int reviewsCount) {}
