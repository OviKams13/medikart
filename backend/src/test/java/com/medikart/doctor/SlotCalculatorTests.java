package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Ranges cut into slots, minus the exceptions (plan 7.5). Civil values only. */
class SlotCalculatorTests {

    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);

    @Test
    void cutsTheRangesOfTheWeekdayInOrder() {
        List<ScheduleRange> schedule = List.of(
                range(ScheduleDay.MON, "14:00", "15:00"),
                range(ScheduleDay.MON, "09:00", "10:00"),
                range(ScheduleDay.TUE, "08:00", "09:00"));

        assertThat(starts(schedule, SlotDuration.MIN_30, List.of()))
                .containsExactly("09:00", "09:30", "14:00", "14:30");
        assertThat(SlotCalculator.slotsOn(MONDAY, schedule, SlotDuration.MIN_60, List.of()))
                .containsExactly(
                        new SlotCalculator.CivilSlot(LocalTime.of(9, 0), LocalTime.of(10, 0)),
                        new SlotCalculator.CivilSlot(LocalTime.of(14, 0), LocalTime.of(15, 0)));
    }

    @Test
    void dropsTheRemainderAndARangeShorterThanOneSlot() {
        assertThat(starts(List.of(range(ScheduleDay.MON, "09:00", "11:00")), SlotDuration.MIN_45, List.of()))
                .containsExactly("09:00", "09:45");
        assertThat(starts(List.of(range(ScheduleDay.MON, "09:00", "09:20")), SlotDuration.MIN_30, List.of()))
                .isEmpty();
    }

    @Test
    void theLastMinutesOfTheDayDoNotWrapAroundMidnight() {
        assertThat(starts(List.of(range(ScheduleDay.MON, "22:59", "23:59")), SlotDuration.MIN_45, List.of()))
                .containsExactly("22:59");
    }

    @Test
    void removesEverySlotThatAnExceptionTouchesAndOnlyOfItsDate() {
        List<ScheduleRange> schedule = List.of(range(ScheduleDay.MON, "09:00", "12:00"));
        ScheduleException part =
                ScheduleException.partOfDay("a", MONDAY, LocalTime.of(9, 45), LocalTime.of(10, 30), null);

        // 09:30-10:00 is cut by 09:45; 10:30 starts where the leave ends
        assertThat(starts(schedule, SlotDuration.MIN_30, List.of(part)))
                .containsExactly("09:00", "10:30", "11:00", "11:30");
        assertThat(starts(schedule, SlotDuration.MIN_30, List.of(ScheduleException.wholeDay("b", MONDAY, null))))
                .isEmpty();
        assertThat(starts(
                        schedule,
                        SlotDuration.MIN_60,
                        List.of(ScheduleException.wholeDay("c", MONDAY.plusWeeks(1), null))))
                .containsExactly("09:00", "10:00", "11:00");
    }

    private static List<String> starts(
            List<ScheduleRange> schedule, SlotDuration duration, List<ScheduleException> exceptions) {
        return SlotCalculator.slotsOn(MONDAY, schedule, duration, exceptions).stream()
                .map(slot -> slot.start().toString())
                .toList();
    }

    private static ScheduleRange range(ScheduleDay day, String from, String to) {
        return new ScheduleRange(day, LocalTime.parse(from), LocalTime.parse(to));
    }
}
