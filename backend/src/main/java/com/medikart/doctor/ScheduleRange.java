package com.medikart.doctor;

import java.time.LocalTime;

/**
 * One weekly time range of a doctor (ERD E8, embedded in {@code doctors.weeklySchedule}). The times
 * are civil times in the doctor's timezone, stored as {@code HH:mm} strings. The rules are checked
 * by {@link ScheduleValidator} on every write.
 *
 * @param dayOfWeek day of the week
 * @param from start
 * @param to end, after {@code from}, never {@code 00:00}
 */
public record ScheduleRange(ScheduleDay dayOfWeek, LocalTime from, LocalTime to) {}
