package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * The edge cases of slot computation through the real API and database (plan 7.10). Now is Monday
 * 2027-01-04 at 10:00 in Lubumbashi unless a test moves it.
 */
class SlotEdgeCaseTests extends AvailabilityApiTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    // ---- midnight ------------------------------------------------------------------------------

    @Test
    void aSlotAtMidnightBelongsToTheDoctorsDayNotTheUtcDay() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.MON, "00:00", "00:30"));

        assertThat(starts(saved, "2027-01-11")).containsExactly("2027-01-10T22:00:00Z");
        assertThat(starts(saved, "2027-01-10")).isEmpty();
        assertThat(days(saved)).containsExactly("2027-01-11", "2027-01-18");
    }

    @Test
    void todayChangesAtTheDoctorsMidnight() throws Exception {
        Doctor saved =
                doctor(LUBUMBASHI, range(ScheduleDay.MON, "23:00", "23:30"), range(ScheduleDay.TUE, "09:00", "09:30"));
        now(Instant.parse("2027-01-04T22:30:00Z")); // Tuesday 00:30 in Lubumbashi, still Monday in UTC

        assertThat(days(saved)).startsWith("2027-01-05").doesNotContain("2027-01-04");
    }

    // ---- a range that the duration does not divide ---------------------------------------------

    @Test
    void theRestOfARangeIsNotASlot() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));
        // The validator refuses such a range on write: put it in the database as an old document would
        mongoTemplate
                .getCollection("doctors")
                .updateOne(
                        new Document("_id", new ObjectId(saved.id())),
                        new Document(
                                "$set",
                                new Document(
                                        "weeklySchedule",
                                        List.of(new Document("dayOfWeek", "WED")
                                                .append("from", "09:00")
                                                .append("to", "10:40")))));

        // 09:00, 09:30, 10:00; the last 10 minutes are lost
        assertThat(starts(saved, "2027-01-06"))
                .containsExactly("2027-01-06T07:00:00Z", "2027-01-06T07:30:00Z", "2027-01-06T08:00:00Z");
    }

    // ---- two zones -----------------------------------------------------------------------------

    @Test
    void aKinshasaDoctorSeenFromLubumbashiIsOneHourLater() throws Exception {
        Doctor saved = doctor(KINSHASA, range(ScheduleDay.WED, "09:00", "09:30"));

        List<String> found = starts(saved, "2027-01-06");

        assertThat(found).containsExactly("2027-01-06T08:00:00Z");
        assertThat(seenFrom(found.getFirst(), LUBUMBASHI).toLocalTime()).isEqualTo(LocalTime.of(10, 0));
    }

    @Test
    void aLubumbashiMidnightIsThePreviousEveningInKinshasa() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "00:00", "00:30"));

        ZonedDateTime inKinshasa = seenFrom(starts(saved, "2027-01-06").getFirst(), KINSHASA);

        assertThat(inKinshasa.toLocalDate()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(inKinshasa.toLocalTime()).isEqualTo(LocalTime.of(23, 0));
    }

    // ---- leave ---------------------------------------------------------------------------------

    @Test
    void leaveForAWholeDayRemovesTheDay() throws Exception {
        Doctor saved = doctors.insert(newDoctor(LUBUMBASHI, true)
                .withSchedule(
                        List.of(range(ScheduleDay.WED, "09:00", "10:00")),
                        List.of(ScheduleException.wholeDay("a", LocalDate.of(2027, 1, 6), "Congé"))));

        assertThat(starts(saved, "2027-01-06")).isEmpty();
        assertThat(days(saved)).containsExactly("2027-01-13");
    }

    @Test
    void leaveForPartOfADayKeepsTheRest() throws Exception {
        Doctor saved = doctors.insert(newDoctor(LUBUMBASHI, true)
                .withSchedule(
                        List.of(range(ScheduleDay.WED, "09:00", "11:00")),
                        List.of(ScheduleException.partOfDay(
                                "a", LocalDate.of(2027, 1, 6), LocalTime.of(9, 30), LocalTime.of(10, 15), null))));

        // local 09:00 and 10:30 remain; 09:30 and 10:00 are touched by the leave
        assertThat(starts(saved, "2027-01-06")).containsExactly("2027-01-06T07:00:00Z", "2027-01-06T08:30:00Z");
        assertThat(days(saved)).contains("2027-01-06");
    }

    // ---- today ---------------------------------------------------------------------------------

    @Test
    void todayInsideARangeStartsThirtyMinutesFromNow() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.MON, "09:00", "12:00"));

        // 10:00 local: 10:30 is exactly 30 minutes ahead, so it is kept
        assertThat(starts(saved, "2027-01-04"))
                .containsExactly("2027-01-04T08:30:00Z", "2027-01-04T09:00:00Z", "2027-01-04T09:30:00Z");

        now(MONDAY_TEN.plusSeconds(1));
        assertThat(starts(saved, "2027-01-04")).startsWith("2027-01-04T09:00:00Z");
    }

    @Test
    void todayAfterTheLastRangeIsNotAvailable() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.MON, "09:00", "12:00"));
        now(Instant.parse("2027-01-04T11:00:00Z")); // 13:00 local

        assertThat(starts(saved, "2027-01-04")).isEmpty();
        assertThat(days(saved)).startsWith("2027-01-11");
    }

    // ---- the window ----------------------------------------------------------------------------

    @Test
    void theLastDayIsOpenOnlyUpToTheSameTimeFourteenDaysLater() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.MON, "09:00", "12:00"));

        // Monday 18 at 10:00 local is exactly 14 x 24 h ahead: included; 10:30 is not
        assertThat(starts(saved, "2027-01-18"))
                .containsExactly("2027-01-18T07:00:00Z", "2027-01-18T07:30:00Z", "2027-01-18T08:00:00Z");
        assertThat(starts(saved, "2027-01-25")).isEmpty();
        assertThat(days(saved)).containsExactly("2027-01-04", "2027-01-11", "2027-01-18");
    }

    @Test
    void theLastDayIsClosedWhenItsFirstSlotIsTooFar() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.MON, "09:00", "12:00"));
        now(Instant.parse("2027-01-04T06:00:00Z")); // 08:00 local: Monday 18 at 09:00 is 14 days and 1 h ahead

        assertThat(starts(saved, "2027-01-18")).isEmpty();
        assertThat(days(saved)).containsExactly("2027-01-04", "2027-01-11");
    }

    // ---- no range ------------------------------------------------------------------------------

    @Test
    void aDayWithoutARangeHasNothing() throws Exception {
        Doctor saved = doctor(LUBUMBASHI, range(ScheduleDay.WED, "09:00", "10:00"));

        assertThat(starts(saved, "2027-01-07")).isEmpty(); // Thursday
        assertThat(days(saved)).doesNotContain("2027-01-07");
    }

    private static ZonedDateTime seenFrom(String instant, String zone) {
        return Instant.parse(instant).atZone(ZoneId.of(zone));
    }
}
