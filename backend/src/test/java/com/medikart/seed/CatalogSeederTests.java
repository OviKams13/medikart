package com.medikart.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
import com.medikart.clinic.Clinic;
import com.medikart.clinic.ClinicRepository;
import com.medikart.doctor.Doctor;
import com.medikart.doctor.DoctorRepository;
import com.medikart.doctor.SearchText;
import com.medikart.reference.Specialty;
import com.medikart.reference.SpecialtyRepository;
import com.medikart.reference.Symptom;
import com.medikart.reference.SymptomRepository;
import com.medikart.user.User;
import com.medikart.user.UserRepository;
import com.medikart.user.UserRole;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextQuery;

/**
 * The seed (plan 6.5) with the switch on: it runs at startup after the migrations, loads only
 * fictional data, is idempotent and never overwrites. Its own application context and database
 * (the property differs), so nothing here leaks into other tests.
 */
@SpringBootTest(properties = "medikart.seed.enabled=true")
@Import(TestcontainersConfiguration.class)
class CatalogSeederTests {

    @Autowired
    private CatalogSeeder seeder;

    @Autowired
    private SpecialtyRepository specialties;

    @Autowired
    private SymptomRepository symptoms;

    @Autowired
    private ClinicRepository clinics;

    @Autowired
    private UserRepository users;

    @Autowired
    private DoctorRepository doctors;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void loadedTheCatalogAtStartup() {
        assertThat(clinics.count()).isEqualTo(5);
        assertThat(users.count()).isEqualTo(16);
        assertThat(doctors.count()).isEqualTo(16);
    }

    @Test
    void createsNoReferenceData() {
        // Specialties and symptoms belong to the migration _0007: the seed has none of its own.
        assertThat(specialties.findAll()).noneSatisfy(s -> assertThat(s.id()).startsWith("5eed"));
        assertThat(symptoms.findAll()).noneSatisfy(s -> assertThat(s.id()).startsWith("5eed"));
        assertThat(specialties.count()).isEqualTo(10);
        assertThat(symptoms.count()).isEqualTo(4);
    }

    @Test
    void usesTheReferenceDataOfTheMigration() {
        assertThat(specialties.findAll())
                .extracting(Specialty::code)
                .containsExactlyInAnyOrder(
                        "GENERAL_MEDICINE",
                        "PULMONOLOGY",
                        "NEUROLOGY",
                        "GASTROENTEROLOGY",
                        "DERMATOLOGY",
                        "PEDIATRICS",
                        "GYNECOLOGY",
                        "CARDIOLOGY",
                        "DENTISTRY",
                        "OPHTHALMOLOGY");
        assertThat(symptoms.findByCode("COUGH"))
                .get()
                .extracting(Symptom::specialtyCodes)
                .isEqualTo(List.of("GENERAL_MEDICINE", "PULMONOLOGY"));
        assertThat(symptoms.findByCode("FEVER"))
                .get()
                .extracting(Symptom::specialtyCodes)
                .isEqualTo(List.of("GENERAL_MEDICINE"));
    }

    @Test
    void everyReferenceInTheSeedPointsToSomethingThatExists() {
        Set<String> specialtyCodes =
                Set.copyOf(specialties.findAll().stream().map(Specialty::code).toList());
        Set<String> clinicIds =
                Set.copyOf(clinics.findAll().stream().map(Clinic::id).toList());
        Set<String> userIds = Set.copyOf(users.findAll().stream().map(User::id).toList());

        symptoms.findAll().forEach(symptom -> assertThat(specialtyCodes).containsAll(symptom.specialtyCodes()));
        for (Doctor doctor : doctors.findAll()) {
            assertThat(specialtyCodes).contains(doctor.specialtyCode());
            assertThat(userIds).contains(doctor.userId());
            if (doctor.clinicId() != null) {
                assertThat(clinicIds).contains(doctor.clinicId());
            }
        }
    }

    @Test
    void aSecondRunChangesNothing() {
        SeedReport report = seeder.seed();

        assertThat(report.created()).isZero();
        assertThat(report.skipped()).isEqualTo(5 + 16 + 16);
        assertThat(doctors.count()).isEqualTo(16);
        assertThat(users.count()).isEqualTo(16);
    }

    @Test
    void neverOverwritesWhatSomeoneChanged() {
        String doctorId = SeedIds.doctor(1);
        String clinicId = SeedIds.clinic(1);
        mongoTemplate
                .getCollection("doctors")
                .updateOne(
                        new Document("_id", new org.bson.types.ObjectId(doctorId)),
                        new Document("$set", new Document("about", "Edited by an administrator")));
        mongoTemplate
                .getCollection("clinics")
                .updateOne(
                        new Document("_id", new org.bson.types.ObjectId(clinicId)),
                        new Document("$set", new Document("name", "Renamed clinic")));

        seeder.seed();

        assertThat(doctors.findById(doctorId)).get().extracting(Doctor::about).isEqualTo("Edited by an administrator");
        assertThat(clinics.findById(clinicId)).get().extracting(Clinic::name).isEqualTo("Renamed clinic");
    }

    @Test
    void leavesAlonePeopleWhoAreNotTheSeed() {
        // Someone else already owns the Firebase uid of seed doctor 07: the seed adds neither a
        // second account nor a doctor for it, and does not touch the existing account.
        users.deleteById(SeedIds.doctorUser(7));
        doctors.deleteById(SeedIds.doctor(7));
        User stranger = users.insert(new User(
                null,
                "seed:doctor:07",
                UserRole.PATIENT,
                null,
                "someone@example.org",
                "Real Person",
                null,
                List.of(),
                null,
                null,
                true,
                List.of(),
                java.time.Instant.parse("2026-01-01T00:00:00Z"),
                java.time.Instant.parse("2026-01-01T00:00:00Z"),
                null,
                null,
                null));
        try {
            seeder.seed();

            assertThat(users.findById(stranger.id())).contains(stranger);
            assertThat(users.findById(SeedIds.doctorUser(7))).isEmpty();
            assertThat(doctors.findById(SeedIds.doctor(7))).isEmpty();
        } finally {
            users.deleteById(stranger.id());
            seeder.seed(); // restore the seed for the other tests
        }
    }

    @Test
    void theSearchFieldsAreComputedByTheBackendForTheSeedToo() {
        Doctor eloise = doctors.findById(SeedIds.doctor(12)).orElseThrow();

        assertThat(eloise.fullName()).isEqualTo("Éloïse Kabeya Mutamba");
        assertThat(eloise.searchName()).isEqualTo("eloise kabeya mutamba");
        assertThat(eloise.searchKeywords()).contains("eloise kabeya mutamba", "pediatrie", "pediatrics");
        for (Doctor doctor : doctors.findAll()) {
            assertThat(doctor.searchName()).isEqualTo(SearchText.normalize(doctor.fullName()));
            assertThat(doctor.searchKeywords()).contains(doctor.searchName());
            assertThat(doctor.searchKeywords())
                    .allSatisfy(keyword -> assertThat(keyword).isEqualTo(SearchText.normalize(keyword)));
        }
    }

    @Test
    void onlyVerifiedActiveDoctorsWithAScheduleAreListed() {
        List<Doctor> listed =
                doctors.findAll().stream().filter(Doctor::isListed).toList();

        assertThat(listed).hasSize(13);
        assertThat(doctors.findById(SeedIds.doctor(14)))
                .get()
                .extracting(Doctor::isListed)
                .isEqualTo(false);
        assertThat(doctors.findById(SeedIds.doctor(15)))
                .get()
                .extracting(Doctor::isListed)
                .isEqualTo(false);
        // verified and active, hidden only for want of a schedule
        assertThat(doctors.findById(SeedIds.doctor(16))).get().satisfies(doctor -> {
            assertThat(doctor.isVerified()).isTrue();
            assertThat(doctor.isActive()).isTrue();
            assertThat(doctor.weeklySchedule()).isEmpty();
            assertThat(doctor.isListed()).isFalse();
        });
    }

    @Test
    void everyOtherDoctorHasAScheduleThatFitsItsSlotDuration() {
        for (Doctor doctor : doctors.findAll()) {
            if (doctor.id().equals(SeedIds.doctor(16))) {
                continue;
            }
            assertThat(doctor.weeklySchedule())
                    .as(doctor.fullName())
                    .isNotEmpty()
                    .allSatisfy(range -> assertThat(
                                    Duration.between(range.from(), range.to()).toMinutes()
                                            % doctor.slotDurationMin().minutes())
                            .isZero());
        }
    }

    @Test
    void prefixSearchIsCorrectOnTheSeed() {
        assertThat(searchNamePrefix("elo")).containsExactly("Éloïse Kabeya Mutamba");
        assertThat(searchNamePrefix("GRACE")).containsExactly("Grâce Mwamba Kalenga");
        assertThat(searchNamePrefix("zzz")).isEmpty();
    }

    @Test
    void symptomFilterIsCorrectOnTheSeed() {
        // COUGH -> GENERAL_MEDICINE and PULMONOLOGY, listed doctors only
        List<String> codes = symptoms.findByCode("COUGH").orElseThrow().specialtyCodes();
        List<Doctor> found = mongoTemplate.find(
                Query.query(
                        Criteria.where("isListed").is(true).and("specialtyCode").in(codes)),
                Doctor.class);

        assertThat(found)
                .extracting(Doctor::fullName)
                .containsExactlyInAnyOrder(
                        "Grâce Mwamba Kalenga",
                        "Dieudonné Ilunga Banza",
                        "Chantal Mwenze Kisimba",
                        "Olivier Ngoy Kyungu");
    }

    @Test
    void textSearchFindsBySpecialtyAndSymptomInBothLanguages() {
        assertThat(text("pneumologie")).extracting(Doctor::fullName).contains("Olivier Ngoy Kyungu");
        assertThat(text("pulmonology")).extracting(Doctor::fullName).contains("Olivier Ngoy Kyungu");
        assertThat(text("fievre"))
                .extracting(Doctor::specialtyCode)
                .contains("GENERAL_MEDICINE")
                .doesNotContain("CARDIOLOGY");
        assertThat(text("headache")).extracting(Doctor::specialtyCode).contains("NEUROLOGY");
    }

    @Test
    void theDataIsFictional() {
        for (User user : users.findAll()) {
            assertThat(user.phone()).isNull();
            assertThat(user.photoUrl()).isNull();
            assertThat(user.email()).endsWith("@medikart.example");
            assertThat(user.firebaseUid()).startsWith("seed:doctor:");
            assertThat(user.role()).isEqualTo(UserRole.DOCTOR);
            assertThat(user.authProviders())
                    .extracting(provider -> provider.value())
                    .containsExactly("password");
        }
        assertThat(clinics.findAll()).allSatisfy(clinic -> {
            assertThat(clinic.phone()).isNull();
            assertThat(clinic.address().country()).isEqualTo("CD");
            assertThat(clinic.address().city()).isEqualTo("Lubumbashi");
        });
        assertThat(doctors.findAll())
                .allSatisfy(doctor -> assertThat(doctor.photoUrl()).isNull());
        // every seeded id is recognisable
        assertThat(doctors.findAll())
                .allSatisfy(doctor -> assertThat(doctor.id()).startsWith("5eed"));
    }

    @Test
    void ratingsAreNotInvented() {
        assertThat(doctors.findAll()).allSatisfy(doctor -> {
            assertThat(doctor.ratingAvg()).isNull();
            assertThat(doctor.reviewsCount()).isZero();
            assertThat(doctor.patientsCount()).isZero();
        });
    }

    private List<String> searchNamePrefix(String typed) {
        return mongoTemplate
                .find(
                        Query.query(Criteria.where("isListed")
                                .is(true)
                                .and("searchName")
                                .regex("^" + SearchText.normalize(typed))),
                        Doctor.class)
                .stream()
                .map(Doctor::fullName)
                .toList();
    }

    private List<Doctor> text(String words) {
        return mongoTemplate.find(
                new TextQuery(words).addCriteria(Criteria.where("isListed").is(true)), Doctor.class);
    }
}
