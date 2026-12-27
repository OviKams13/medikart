package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medikart.TestcontainersConfiguration;
import com.medikart.common.migration.changes._0007__ReferenceData;
import com.medikart.reference.LocalizedLabel;
import com.medikart.reference.Specialty;
import com.medikart.reference.SpecialtyRepository;
import com.medikart.reference.Symptom;
import com.medikart.reference.SymptomRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * The DOCTOR document (ERD E7) on a real MongoDB with the migration indexes: storage types, and
 * the fields the backend computes on every write (plan 6.3 and 6.6, ERD RI-22).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DoctorRepositoryTests {

    private static final Instant INVITED = Instant.parse("2026-12-01T08:00:00Z");

    @Autowired
    private DoctorRepository doctors;

    @Autowired
    private SpecialtyRepository specialties;

    @Autowired
    private SymptomRepository symptoms;

    @Autowired
    private MongoTemplate mongoTemplate;

    // deleteAll, never drop: dropping a collection would also drop the migration's indexes
    @BeforeEach
    void clear() {
        doctors.deleteAll();
        symptoms.deleteAll();
        specialties.deleteAll();
    }

    // The database is shared with the other tests: give back the reference data of _0007.
    @AfterEach
    void restoreReferenceData() {
        clear();
        new _0007__ReferenceData().apply(mongoTemplate.getDb());
    }

    @BeforeEach
    void referenceData() {
        specialties.insert(
                new Specialty(null, "PEDIATRICS", new LocalizedLabel("Pédiatrie", "Pediatrics"), null, true, 1));
        specialties.insert(
                new Specialty(null, "CARDIOLOGY", new LocalizedLabel("Cardiologie", "Cardiology"), null, true, 2));
        symptoms.insert(new Symptom(
                null, "FEVER", new LocalizedLabel("Fièvre", "Fever"), "🤒", List.of("PEDIATRICS"), true, 1));
        symptoms.insert(new Symptom(
                null,
                "COUGH",
                new LocalizedLabel("Toux", "Cough"),
                "😷",
                List.of("PEDIATRICS", "CARDIOLOGY"),
                true,
                2));
    }

    @Test
    void computesTheSearchFieldsOnInsert() {
        Doctor saved = doctors.insert(doctor("Éloïse Kabeya", "PEDIATRICS", true, true));

        assertThat(saved.searchName()).isEqualTo("eloise kabeya");
        assertThat(saved.searchKeywords())
                .containsExactly("eloise kabeya", "pediatrie", "pediatrics", "fievre", "fever", "toux", "cough");
        Document stored = raw(saved);
        assertThat(stored.getString("searchName")).isEqualTo("eloise kabeya");
        assertThat(stored.getList("searchKeywords", String.class)).containsExactlyElementsOf(saved.searchKeywords());
    }

    @Test
    void replacesAnythingTheCallerPutInTheComputedFields() {
        Doctor forged = new Doctor(
                null,
                new ObjectId().toHexString(),
                null,
                "CARDIOLOGY",
                "Josué Mwila",
                "FORGED",
                null,
                null,
                null,
                new Money(10, Currency.USD),
                "Africa/Lubumbashi",
                SlotDuration.MIN_30,
                List.of(),
                List.of(),
                0,
                null,
                0,
                List.of("forged"),
                true,
                false,
                true,
                INVITED,
                null,
                null,
                null);

        Doctor saved = doctors.insert(forged);

        assertThat(saved.searchName()).isEqualTo("josue mwila");
        assertThat(saved.searchKeywords()).doesNotContain("forged").contains("josue mwila", "cardiologie", "toux");
        assertThat(saved.isListed()).isFalse(); // inactive, whatever the caller said
    }

    @Test
    void recomputesOnEveryUpdateAndKeepsCreatedAt() {
        Doctor saved = doctors.insert(doctor("Éloïse Kabeya", "PEDIATRICS", true, true));

        Doctor renamed = doctors.save(new Doctor(
                saved.id(),
                saved.userId(),
                saved.clinicId(),
                "CARDIOLOGY",
                "Chantal Mwamba",
                saved.searchName(),
                null,
                null,
                null,
                saved.fee(),
                saved.timezone(),
                saved.slotDurationMin(),
                saved.weeklySchedule(),
                saved.exceptions(),
                0,
                null,
                0,
                saved.searchKeywords(),
                true,
                true,
                true,
                INVITED,
                null,
                saved.createdAt(),
                saved.updatedAt()));

        assertThat(renamed.searchName()).isEqualTo("chantal mwamba");
        assertThat(renamed.searchKeywords())
                .contains("chantal mwamba", "cardiologie")
                .doesNotContain("pediatrie");
        assertThat(renamed.createdAt()).isEqualTo(saved.createdAt());
        assertThat(renamed.updatedAt()).isAfterOrEqualTo(saved.updatedAt());
    }

    @Test
    void isListedIsVerifiedAndActiveWithAWeeklyRange() {
        assertThat(doctors.insert(doctor("A One", "PEDIATRICS", true, true)).isListed())
                .isTrue();
        assertThat(doctors.insert(doctor("B Two", "PEDIATRICS", false, true)).isListed())
                .isFalse();
        assertThat(doctors.insert(doctor("C Three", "PEDIATRICS", true, false)).isListed())
                .isFalse();
        assertThat(doctors.insert(doctor("D Four", "PEDIATRICS", true, true).withSchedule(List.of(), List.of()))
                        .isListed())
                .isFalse();
    }

    @Test
    void hidesADoctorWhoLosesTheLastRangeAndShowsThemAgain() {
        Doctor saved = doctors.insert(doctor("A One", "PEDIATRICS", true, true));

        Doctor emptied = doctors.save(saved.withSchedule(List.of(), List.of()));
        assertThat(emptied.isListed()).isFalse();

        assertThat(doctors.save(emptied.withSchedule(saved.weeklySchedule(), List.of()))
                        .isListed())
                .isTrue();
    }

    @Test
    void storesTheScheduleAndTheExceptionsAsCivilStrings() {
        ScheduleException leave = ScheduleException.partOfDay(
                "0b6f1c1e-3a51-4e59-9d3c-1f0a5b7e2c11",
                LocalDate.of(2027, 1, 4),
                LocalTime.of(9, 0),
                LocalTime.of(10, 30),
                "Formation");
        Doctor saved = doctors.insert(doctor("A One", "PEDIATRICS", true, true)
                .withSchedule(
                        List.of(new ScheduleRange(ScheduleDay.MON, LocalTime.of(9, 0), LocalTime.of(12, 0))),
                        List.of(leave)));

        Document stored = raw(saved);

        assertThat(stored.getList("weeklySchedule", Document.class))
                .containsExactly(
                        new Document("dayOfWeek", "MON").append("from", "09:00").append("to", "12:00"));
        // "id", not "_id" (ERD E9)
        assertThat(stored.getList("exceptions", Document.class))
                .containsExactly(new Document("id", leave.exceptionId())
                        .append("date", "2027-01-04")
                        .append("allDay", false)
                        .append("from", "09:00")
                        .append("to", "10:30")
                        .append("reason", "Formation"));
        assertThat(doctors.findById(saved.id()))
                .get()
                .extracting(Doctor::exceptions)
                .isEqualTo(List.of(leave));
    }

    @Test
    void refusesAnUnknownSpecialty() {
        assertThatThrownBy(() -> doctors.insert(doctor("A One", "ASTROLOGY", true, true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ASTROLOGY");
        assertThat(doctors.count()).isZero();
    }

    @Test
    void storesEachFieldWithItsErdType() {
        ObjectId clinic = new ObjectId();
        Doctor input = Doctor.create(
                new ObjectId().toHexString(),
                clinic.toHexString(),
                "PEDIATRICS",
                "Éloïse Kabeya",
                null,
                "À propos",
                4,
                new Money(20, Currency.USD),
                "Africa/Lubumbashi",
                SlotDuration.MIN_45,
                true,
                true,
                INVITED);

        Document stored = raw(doctors.insert(input));

        assertThat(stored.get("_id")).isInstanceOf(ObjectId.class);
        assertThat(stored.get("userId")).isInstanceOf(ObjectId.class);
        assertThat(stored.get("clinicId")).isEqualTo(clinic);
        assertThat(stored.get("fee")).isEqualTo(new Document("amount", 20).append("currency", "USD"));
        assertThat(stored.get("slotDurationMin")).isEqualTo(45);
        assertThat(stored.get("yearsExperience")).isEqualTo(4);
        assertThat(stored.get("patientsCount")).isEqualTo(0);
        assertThat(stored.get("reviewsCount")).isEqualTo(0);
        assertThat(stored.get("isVerified")).isEqualTo(true);
        assertThat(stored.get("isActive")).isEqualTo(true);
        assertThat(stored.get("isListed")).isEqualTo(false);
        assertThat(stored.get("invitedAt")).isEqualTo(Date.from(INVITED));
        assertThat(stored.get("createdAt")).isInstanceOf(Date.class);
        assertThat(stored.get("updatedAt")).isInstanceOf(Date.class);
        // null = absent: "New" doctor, no photo, never logged in
        assertThat(stored).doesNotContainKeys("ratingAvg", "photoUrl", "firstLoginAt");
        // no schedule yet: empty arrays, and therefore hidden
        assertThat(stored.getList("weeklySchedule", Document.class)).isEmpty();
        assertThat(stored.getList("exceptions", Document.class)).isEmpty();
    }

    @Test
    void defaultsTheSlotDurationToThirtyMinutes() {
        Doctor saved = doctors.insert(Doctor.create(
                new ObjectId().toHexString(),
                null,
                "PEDIATRICS",
                "A One",
                null,
                null,
                null,
                new Money(0, Currency.CDF),
                "Africa/Lubumbashi",
                null,
                true,
                true,
                INVITED));

        assertThat(raw(saved).get("slotDurationMin")).isEqualTo(30);
        assertThat(doctors.findById(saved.id()))
                .get()
                .extracting(Doctor::slotDurationMin)
                .isEqualTo(SlotDuration.MIN_30);
    }

    @Test
    void readsBackWhatItWrote() {
        Doctor saved = doctors.insert(doctor("Éloïse Kabeya", "PEDIATRICS", true, true));

        assertThat(doctors.findById(saved.id())).contains(saved);
        assertThat(doctors.findByUserId(saved.userId())).contains(saved);
    }

    @Test
    void oneDoctorPerAccount() {
        Doctor first = doctors.insert(doctor("A One", "PEDIATRICS", true, true));

        assertThatThrownBy(() -> doctors.insert(Doctor.create(
                        first.userId(),
                        null,
                        "PEDIATRICS",
                        "B Two",
                        null,
                        null,
                        null,
                        new Money(1, Currency.USD),
                        "Africa/Lubumbashi",
                        null,
                        true,
                        true,
                        INVITED)))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void thePrefixSearchFindsANameWithoutAccentsOrCase() {
        doctors.insert(doctor("Éloïse Kabeya", "PEDIATRICS", true, true));
        doctors.insert(doctor("Josué Mwila", "CARDIOLOGY", true, true));

        List<Doctor> found = mongoTemplate.find(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("searchName")
                                .regex("^" + SearchText.normalize("ÉLO"))),
                Doctor.class);

        assertThat(found).extracting(Doctor::fullName).containsExactly("Éloïse Kabeya");
    }

    @Test
    void theTextSearchFindsASymptomInFrenchOrEnglishWithoutAccents() {
        doctors.insert(doctor("Éloïse Kabeya", "PEDIATRICS", true, true)); // fever, cough
        doctors.insert(doctor("Josué Mwila", "CARDIOLOGY", true, true)); // cough only

        assertThat(textSearch("fievre")).extracting(Doctor::fullName).containsExactly("Éloïse Kabeya");
        assertThat(textSearch("fever")).extracting(Doctor::fullName).containsExactly("Éloïse Kabeya");
        assertThat(textSearch("toux"))
                .extracting(Doctor::fullName)
                .containsExactlyInAnyOrder("Éloïse Kabeya", "Josué Mwila");
    }

    private List<Doctor> textSearch(String text) {
        return mongoTemplate.find(new org.springframework.data.mongodb.core.query.TextQuery(text), Doctor.class);
    }

    private Doctor doctor(String name, String specialty, boolean verified, boolean active) {
        return Doctor.create(
                        new ObjectId().toHexString(),
                        null,
                        specialty,
                        name,
                        null,
                        null,
                        null,
                        new Money(20, Currency.USD),
                        "Africa/Lubumbashi",
                        SlotDuration.MIN_30,
                        verified,
                        active,
                        INVITED)
                .withSchedule(
                        List.of(new ScheduleRange(ScheduleDay.MON, LocalTime.of(9, 0), LocalTime.of(12, 0))),
                        List.of());
    }

    private Document raw(Doctor doctor) {
        return mongoTemplate
                .getCollection("doctors")
                .find(new Document("_id", new ObjectId(doctor.id())))
                .first();
    }
}
