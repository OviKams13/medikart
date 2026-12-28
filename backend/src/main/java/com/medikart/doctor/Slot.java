package com.medikart.doctor;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * A time span in instants (UTC): a slot of a doctor, or a period already booked. {@code endAt} is
 * excluded.
 */
public record Slot(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant startAt,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant endAt) {

    /** True when the two share some time; touching is not overlapping. */
    boolean overlaps(Slot other) {
        return startAt.isBefore(other.endAt) && endAt.isAfter(other.startAt);
    }
}
