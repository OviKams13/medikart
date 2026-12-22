package com.medikart.doctor;

import java.util.Arrays;

/**
 * Duration of a consultation slot in minutes (ERD enum {@code SlotDuration}: 10, 15, 20, 30, 45,
 * 60). Stored as the integer: see {@link DoctorMongoConverters}.
 */
public enum SlotDuration {
    MIN_10(10),
    MIN_15(15),
    MIN_20(20),
    MIN_30(30),
    MIN_45(45),
    MIN_60(60);

    /** ERD default. */
    public static final SlotDuration DEFAULT = MIN_30;

    private final int minutes;

    SlotDuration(int minutes) {
        this.minutes = minutes;
    }

    public int minutes() {
        return minutes;
    }

    /** @throws IllegalArgumentException for a duration the ERD does not allow */
    public static SlotDuration fromMinutes(int minutes) {
        return Arrays.stream(values())
                .filter(duration -> duration.minutes == minutes)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown slot duration: " + minutes));
    }
}
