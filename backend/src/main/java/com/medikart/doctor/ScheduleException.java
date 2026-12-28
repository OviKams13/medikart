package com.medikart.doctor;

import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * Leave or one-off unavailability (ERD E9, embedded in {@code doctors.exceptions}). Date and times
 * are civil values in the doctor's timezone.
 *
 * @param exceptionId UUID, unique in the array, stored as {@code id} (D1.7-14). Not named {@code
 *     id} in Java: Spring Data would store a property of that name as {@code _id}
 * @param date day concerned
 * @param allDay the whole day is blocked; {@code from} and {@code to} are then not used
 * @param from start of the blocked range, required when not {@code allDay}
 * @param to end of the blocked range (excluded), required when not {@code allDay}
 * @param reason at most 200 characters, may be null
 */
public record ScheduleException(
        @Field("id") String exceptionId, LocalDate date, boolean allDay, LocalTime from, LocalTime to, String reason) {

    public static ScheduleException wholeDay(String exceptionId, LocalDate date, String reason) {
        return new ScheduleException(exceptionId, date, true, null, null, reason);
    }

    public static ScheduleException partOfDay(
            String exceptionId, LocalDate date, LocalTime from, LocalTime to, String reason) {
        return new ScheduleException(exceptionId, date, false, from, to, reason);
    }
}
