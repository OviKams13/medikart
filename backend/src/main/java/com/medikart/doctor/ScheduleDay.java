package com.medikart.doctor;

import java.time.DayOfWeek;

/**
 * Day of a weekly range (ERD enum {@code DayOfWeek}: MON … SUN), stored as these names. Not {@link
 * DayOfWeek}, whose names are {@code MONDAY} … {@code SUNDAY}. Declared Monday first, in the same
 * order as the Java enum.
 */
public enum ScheduleDay {
    MON,
    TUE,
    WED,
    THU,
    FRI,
    SAT,
    SUN;

    public static ScheduleDay of(DayOfWeek day) {
        return values()[day.ordinal()];
    }
}
