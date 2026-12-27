package com.medikart.doctor;

import com.medikart.clinic.Clinic;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The timezone of a doctor, the reference of the schedule (plan 7.6, report §8.7, ERD E7 {@code
 * timezone}). The DRC has two, without daylight saving time: {@code Africa/Kinshasa} (UTC+1) and
 * {@code Africa/Lubumbashi} (UTC+2, the default). Civil days of the calendar are days of this zone;
 * the API sends instants, which each phone shows in its own zone.
 *
 * <p>Nothing here reads the JVM default zone or the system clock: "now" is given by the caller from
 * the server {@code Clock}.
 */
record DoctorZone(ZoneId id) {

    static DoctorZone of(String timezone) {
        return new DoctorZone(ZoneId.of(timezone == null || timezone.isBlank() ? Clinic.DEFAULT_TIMEZONE : timezone));
    }

    /** The civil day of this instant for the doctor. */
    LocalDate dateOf(Instant instant) {
        return LocalDate.ofInstant(instant, id);
    }

    /** The instants of a civil slot on a civil day. */
    Slot at(LocalDate date, SlotCalculator.CivilSlot slot) {
        return new Slot(
                date.atTime(slot.start()).atZone(id).toInstant(),
                date.atTime(slot.end()).atZone(id).toInstant());
    }
}
