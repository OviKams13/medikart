package com.medikart.doctor;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The free slots of a listed doctor (plan 7.8 and 7.9): schedule − exceptions − booked periods,
 * inside the booking window. Computed on demand from the server clock.
 */
@Service
class AvailabilityService {

    private final DoctorCatalogService catalog;
    private final BookedPeriods bookedPeriods;
    private final Clock clock;

    AvailabilityService(DoctorCatalogService catalog, BookedPeriods bookedPeriods, Clock clock) {
        this.catalog = catalog;
        this.bookedPeriods = bookedPeriods;
        this.clock = clock;
    }

    /** The days of the doctor with at least one free slot (EF-14: the others are grayed out). */
    AvailableDaysResponse availableDays(String doctorId) {
        Calendar calendar = calendarOf(doctorId);
        List<LocalDate> days = calendar.window().days(calendar.zone()).stream()
                .filter(day -> !calendar.freeSlotsOn(day).isEmpty())
                .toList();
        return new AvailableDaysResponse(calendar.zone().id().getId(), days);
    }

    /** The free slots of one civil day of the doctor; none for a day outside the window. */
    SlotsResponse slots(String doctorId, LocalDate date) {
        Calendar calendar = calendarOf(doctorId);
        return new SlotsResponse(date, calendar.zone().id().getId(), calendar.freeSlotsOn(date));
    }

    private Calendar calendarOf(String doctorId) {
        Doctor doctor = catalog.listedDoctor(doctorId);
        BookingWindow window = BookingWindow.at(clock.instant()); // one "now" for the whole answer
        // the last slot of the window ends up to one slot after it
        Duration slot = Duration.ofMinutes(doctor.slotDurationMin().minutes());
        List<Slot> booked = bookedPeriods.between(
                doctor.id(), window.earliest(), window.latest().plus(slot));
        return new Calendar(doctor, DoctorZone.of(doctor.timezone()), window, booked);
    }

    private record Calendar(Doctor doctor, DoctorZone zone, BookingWindow window, List<Slot> booked) {

        List<Slot> freeSlotsOn(LocalDate date) {
            return SlotCalculator.slotsOn(date, doctor.weeklySchedule(), doctor.slotDurationMin(), doctor.exceptions())
                    .stream()
                    .map(civil -> zone.at(date, civil))
                    .filter(slot -> window.allows(slot.startAt()))
                    .filter(slot -> booked.stream().noneMatch(slot::overlaps))
                    .toList();
        }
    }
}
