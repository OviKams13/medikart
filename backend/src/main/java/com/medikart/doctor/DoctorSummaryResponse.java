package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A doctor card (lists and search, decision D1.1-12: name, specialty, rating, fee). Only listed
 * doctors are ever returned.
 *
 * @param id ObjectId as a string
 * @param ratingAvg null while the doctor has no rating ("New")
 */
public record DoctorSummaryResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String fullName,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) SpecialtyRef specialty,
        @Schema(nullable = true) String clinicName,
        @Schema(nullable = true) String photoUrl,
        @Schema(nullable = true) Integer yearsExperience,
        @Schema(nullable = true) Double ratingAvg,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int reviewsCount,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Money fee) {}
