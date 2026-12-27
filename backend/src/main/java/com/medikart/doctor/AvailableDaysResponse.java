package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code GET /doctors/{id}/available-days}.
 *
 * @param timezone timezone of the doctor, the one of these civil days
 * @param days days of the booking window with at least one free slot, in order
 */
public record AvailableDaysResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String timezone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<LocalDate> days) {}
