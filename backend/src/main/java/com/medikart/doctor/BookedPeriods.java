package com.medikart.doctor;

import java.time.Instant;
import java.util.List;

/**
 * <b>The one place where booked appointments are taken out of the slots</b> (report §8.1). There are
 * no appointments before point 8: {@link NoBookedPeriods} answers for now. Point 8 replaces it with
 * the active appointments ({@code BOOKED}, {@code IN_CALL}) of the doctor, and deletes it.
 *
 * <p>A slot is dropped when it overlaps a booked period, not only when it starts at the same time:
 * the duration may have changed since the booking (ERD D1.6-13).
 */
public interface BookedPeriods {

    /** Every booked period of this doctor that overlaps {@code [from, to)}. */
    List<Slot> between(String doctorId, Instant from, Instant to);
}
