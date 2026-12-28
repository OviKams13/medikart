package com.medikart.doctor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The slots of one civil day (plan 7.5, report §8.1): the ranges of that weekday cut into slots,
 * minus the exceptions of that date. Only civil values, in the doctor's timezone: no clock and no
 * zone here (see {@link DoctorZone} and {@link BookingWindow}). Slots are never stored.
 *
 * <p>Only whole slots count: what is left at the end of a range that the duration does not divide
 * (possible if a stored schedule no longer fits a changed duration) is dropped. A slot is removed
 * when an exception covers any part of it.
 */
final class SlotCalculator {

    /** A slot in civil time: {@code end} is excluded. */
    record CivilSlot(LocalTime start, LocalTime end) {}

    private SlotCalculator() {}

    static List<CivilSlot> slotsOn(
            LocalDate date, List<ScheduleRange> schedule, SlotDuration duration, List<ScheduleException> exceptions) {
        ScheduleDay day = ScheduleDay.of(date.getDayOfWeek());
        List<ScheduleException> ofDate = exceptions.stream()
                .filter(exception -> exception.date().equals(date))
                .toList();
        if (ofDate.stream().anyMatch(ScheduleException::allDay)) {
            return List.of();
        }
        return schedule.stream()
                .filter(range -> range.dayOfWeek() == day)
                .sorted(Comparator.comparing(ScheduleRange::from))
                .flatMap(range -> cut(range, duration.minutes()).stream())
                .filter(slot -> ofDate.stream()
                        .noneMatch(exception -> slot.start().isBefore(exception.to())
                                && slot.end().isAfter(exception.from())))
                .toList();
    }

    // Minutes of the day, not LocalTime.plusMinutes: that one wraps around midnight
    private static List<CivilSlot> cut(ScheduleRange range, int minutes) {
        int from = range.from().toSecondOfDay() / 60;
        int to = range.to().toSecondOfDay() / 60;
        return IntStream.range(0, Math.max(0, to - from) / minutes)
                .mapToObj(i -> new CivilSlot(time(from + i * minutes), time(from + (i + 1) * minutes)))
                .toList();
    }

    private static LocalTime time(int minuteOfDay) {
        return LocalTime.ofSecondOfDay(minuteOfDay * 60L);
    }
}
