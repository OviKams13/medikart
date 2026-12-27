package com.medikart.doctor;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** Nothing is booked until the appointments exist: to be replaced at point 8. */
@Component
class NoBookedPeriods implements BookedPeriods {

    @Override
    public List<Slot> between(String doctorId, Instant from, Instant to) {
        return List.of();
    }
}
