package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code GET /doctors/{id}/slots?date=}.
 *
 * @param date the civil day that was asked for, in the doctor's timezone
 * @param timezone timezone of the doctor, to show "(Lubumbashi time: 14:00)" (EF-14)
 * @param slots free slots in order, as instants
 */
public record SlotsResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate date,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String timezone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Slot> slots) {}
