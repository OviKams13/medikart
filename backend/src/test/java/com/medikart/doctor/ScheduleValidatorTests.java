package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.medikart.common.error.ApiException;
import com.medikart.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The rules of the schedule (plan 7.3, report §8.1, ERD RI-11 and E9), without a database. */
class ScheduleValidatorTests {

    private static final LocalDate DAY = LocalDate.of(2027, 1, 4);

    @Test
    void acceptsTouchingRangesSeveralDaysAndALastMinute() {
        assertThatCode(() -> ScheduleValidator.checkRanges(
                        List.of(
                                range(ScheduleDay.MON, "09:00", "12:00"),
                                range(ScheduleDay.MON, "12:00", "13:00"),
                                range(ScheduleDay.TUE, "09:00", "12:00"),
                                range(ScheduleDay.SUN, "22:59", "23:59")),
                        SlotDuration.MIN_30))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}–{1} crosses midnight")
    @CsvSource({"22:00,02:00", "23:00,00:00", "00:00,00:00", "12:00,09:00"})
    void refusesARangeThatEndsBeforeItStartsOrAtMidnight(String from, String to) {
        assertCode(
                () -> ScheduleValidator.checkRanges(List.of(range(ScheduleDay.MON, from, to)), SlotDuration.MIN_30),
                ErrorCode.CROSSES_MIDNIGHT);
    }

    @ParameterizedTest(name = "{0}–{1} and {2}–{3} overlap")
    @CsvSource({"09:00,12:00,11:00,13:00", "09:00,12:00,09:00,12:00", "09:00,12:00,10:00,11:00"})
    void refusesOverlappingRangesOfOneDayInAnyOrder(String from1, String to1, String from2, String to2) {
        ScheduleRange first = range(ScheduleDay.MON, from1, to1);
        ScheduleRange second = range(ScheduleDay.MON, from2, to2);
        for (List<ScheduleRange> ranges : List.of(List.of(first, second), List.of(second, first))) {
            assertCode(() -> ScheduleValidator.checkRanges(ranges, SlotDuration.MIN_30), ErrorCode.OVERLAPPING_RANGES);
        }
    }

    @Test
    void refusesARangeThatTheSlotDurationDoesNotDivide() {
        ApiException refused = catchThrowableOfType(
                ApiException.class,
                () -> ScheduleValidator.checkRanges(
                        List.of(range(ScheduleDay.MON, "09:00", "12:00")), SlotDuration.MIN_45));
        assertThat(refused).isNull(); // 180 = 4 × 45

        assertCode(
                () -> ScheduleValidator.checkRanges(
                        List.of(range(ScheduleDay.MON, "09:00", "11:00")), SlotDuration.MIN_45),
                ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void refusesMissingValuesAnEmptyRangeAndSeconds() {
        for (ScheduleRange wrong : List.of(
                new ScheduleRange(null, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                new ScheduleRange(ScheduleDay.MON, null, LocalTime.of(10, 0)),
                range(ScheduleDay.MON, "09:00", "09:00"),
                new ScheduleRange(ScheduleDay.MON, LocalTime.of(9, 0, 30), LocalTime.of(10, 0, 30)))) {
            assertCode(
                    () -> ScheduleValidator.checkRanges(List.of(wrong), SlotDuration.MIN_30),
                    ErrorCode.VALIDATION_ERROR);
        }
    }

    @Test
    void acceptsAWholeDayAndAPartOfADay() {
        assertThatCode(() -> ScheduleValidator.checkExceptions(List.of(
                        ScheduleException.wholeDay("a", DAY, null),
                        ScheduleException.partOfDay(
                                "b", DAY, LocalTime.of(9, 0), LocalTime.of(10, 0), "x".repeat(200)))))
                .doesNotThrowAnyException();
    }

    @Test
    void refusesInvalidExceptions() {
        LocalTime nine = LocalTime.of(9, 0);
        for (List<ScheduleException> wrong : List.of(
                List.of(ScheduleException.wholeDay(" ", DAY, null)),
                List.of(ScheduleException.wholeDay("a", DAY, null), ScheduleException.wholeDay("a", DAY, null)),
                List.of(ScheduleException.wholeDay("a", null, null)),
                List.of(ScheduleException.partOfDay("a", DAY, nine, null, null)),
                List.of(ScheduleException.partOfDay("a", DAY, nine, nine, null)),
                List.of(ScheduleException.wholeDay("a", DAY, "x".repeat(201))))) {
            assertCode(() -> ScheduleValidator.checkExceptions(wrong), ErrorCode.VALIDATION_ERROR);
        }
    }

    @Test
    void aNewExceptionIsForTodayOrLater() {
        ScheduleException today = ScheduleException.wholeDay("a", DAY, null);

        assertThatCode(() -> ScheduleValidator.checkNotPast(today, DAY)).doesNotThrowAnyException();
        assertCode(() -> ScheduleValidator.checkNotPast(today, DAY.plusDays(1)), ErrorCode.VALIDATION_ERROR);
    }

    private static ScheduleRange range(ScheduleDay day, String from, String to) {
        return new ScheduleRange(day, LocalTime.parse(from), LocalTime.parse(to));
    }

    private static void assertCode(ThrowingCallable action, ErrorCode code) {
        ApiException refused = catchThrowableOfType(ApiException.class, action);
        assertThat(refused).isNotNull();
        assertThat(refused.code()).isEqualTo(code);
    }
}
