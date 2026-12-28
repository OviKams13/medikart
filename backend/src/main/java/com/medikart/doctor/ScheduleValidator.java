package com.medikart.doctor;

import com.medikart.common.error.ApiException;
import com.medikart.common.error.ErrorCode;
import com.medikart.common.error.FieldDetail;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/**
 * The rules of the schedule and of the exceptions (plan 7.3, report §8.1, ERD E8, E9 and RI-11).
 * Checked before <b>every</b> write of a doctor, so that an invalid schedule is never stored,
 * whoever writes it (the doctor area of point 15, the seed, a script using the repository).
 *
 * <p>Codes (report §10.3): {@code CROSSES_MIDNIGHT} for a range that ends before it starts or at
 * {@code 00:00}, {@code OVERLAPPING_RANGES} for two ranges of a day that share time (touching is
 * allowed), {@code VALIDATION_ERROR} for the rest.
 */
@Component
class ScheduleValidator implements BeforeConvertCallback<Doctor> {

    static final int MAX_REASON_LENGTH = 200;

    @Override
    public Doctor onBeforeConvert(Doctor doctor, String collection) {
        checkRanges(doctor.weeklySchedule(), doctor.slotDurationMin());
        checkExceptions(doctor.exceptions());
        return doctor;
    }

    static void checkRanges(List<ScheduleRange> ranges, SlotDuration slot) {
        for (int i = 0; i < ranges.size(); i++) {
            ScheduleRange range = ranges.get(i);
            String field = "weeklySchedule[" + i + "]";
            if (range.dayOfWeek() == null || range.from() == null || range.to() == null) {
                throw invalid(field, "dayOfWeek, from and to are required");
            }
            checkWholeMinutes(range.from(), field + ".from");
            checkWholeMinutes(range.to(), field + ".to");
            if (range.to().equals(LocalTime.MIDNIGHT) || range.to().isBefore(range.from())) {
                throw refuse(
                        ErrorCode.CROSSES_MIDNIGHT,
                        field + ".to",
                        "A range ends the day it starts, and never at 00:00");
            }
            if (range.to().equals(range.from())) {
                throw invalid(field + ".to", "Must be after from");
            }
            if (Duration.between(range.from(), range.to()).toMinutes() % slot.minutes() != 0) {
                throw invalid(field, "The duration must be a multiple of " + slot.minutes() + " minutes");
            }
        }
        List<ScheduleRange> ordered = ranges.stream()
                .sorted(Comparator.comparing(ScheduleRange::dayOfWeek).thenComparing(ScheduleRange::from))
                .toList();
        for (int i = 1; i < ordered.size(); i++) {
            ScheduleRange previous = ordered.get(i - 1);
            ScheduleRange next = ordered.get(i);
            if (previous.dayOfWeek() == next.dayOfWeek() && next.from().isBefore(previous.to())) {
                throw refuse(
                        ErrorCode.OVERLAPPING_RANGES,
                        "weeklySchedule",
                        "Two ranges of " + next.dayOfWeek() + " overlap");
            }
        }
    }

    static void checkExceptions(List<ScheduleException> exceptions) {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < exceptions.size(); i++) {
            ScheduleException exception = exceptions.get(i);
            String field = "exceptions[" + i + "]";
            if (exception.exceptionId() == null || exception.exceptionId().isBlank()) {
                throw invalid(field + ".id", "Required");
            }
            if (!ids.add(exception.exceptionId())) {
                throw invalid(field + ".id", "Must be unique");
            }
            if (exception.date() == null) {
                throw invalid(field + ".date", "Required");
            }
            if (!exception.allDay()) {
                if (exception.from() == null || exception.to() == null) {
                    throw invalid(field, "from and to are required for part of a day");
                }
                checkWholeMinutes(exception.from(), field + ".from");
                checkWholeMinutes(exception.to(), field + ".to");
                if (!exception.to().isAfter(exception.from())) {
                    throw invalid(field + ".to", "Must be after from");
                }
            }
            if (exception.reason() != null && exception.reason().length() > MAX_REASON_LENGTH) {
                throw invalid(field + ".reason", "At most " + MAX_REASON_LENGTH + " characters");
            }
        }
    }

    /**
     * ERD E9: a new exception is for today or later, "today" being the day in the doctor's timezone.
     * Checked only when it is created (point 15): a past one stays valid on later writes.
     */
    static void checkNotPast(ScheduleException exception, LocalDate todayOfDoctor) {
        if (exception.date().isBefore(todayOfDoctor)) {
            throw invalid("date", "Must be today or later");
        }
    }

    /** Times are stored as {@code HH:mm}: seconds would be dropped silently. */
    private static void checkWholeMinutes(LocalTime time, String field) {
        if (time.getSecond() != 0 || time.getNano() != 0) {
            throw invalid(field, "Expected a time formatted HH:mm");
        }
    }

    private static ApiException invalid(String field, String message) {
        return refuse(ErrorCode.VALIDATION_ERROR, field, message);
    }

    private static ApiException refuse(ErrorCode code, String field, String message) {
        return new ApiException(code, message, List.of(new FieldDetail(field, message)));
    }
}
