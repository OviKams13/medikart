package com.medikart.seed;

import com.medikart.clinic.Clinic;
import com.medikart.clinic.ClinicRepository;
import com.medikart.doctor.Doctor;
import com.medikart.doctor.DoctorRepository;
import com.medikart.reference.Specialty;
import com.medikart.reference.SpecialtyRepository;
import com.medikart.reference.Symptom;
import com.medikart.reference.SymptomRepository;
import com.medikart.user.User;
import com.medikart.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Loads the fictional catalog (plan 6.5): specialties, symptoms, clinics, doctors, and the
 * placeholder account each doctor needs.
 *
 * <ul>
 *   <li><b>Off by default.</b> The bean exists only when {@code medikart.seed.enabled=true}. No
 *       staging or production configuration sets it.
 *   <li><b>After the migrations.</b> It runs on {@link ApplicationReadyEvent}, which Spring
 *       publishes after every startup runner, Flamingock included.
 *   <li><b>Idempotent, insert only.</b> A document is inserted when it is absent and never
 *       updated, so a second run changes nothing, and a document that someone else created or
 *       edited (same fixed id, same business key, same email, same Firebase uid) is left as it is.
 *   <li><b>Search fields by the backend.</b> Doctors are saved through the repository, so {@code
 *       DoctorComputedFields} computes them, exactly as for any other write.
 * </ul>
 */
@Component
@ConditionalOnProperty(prefix = "medikart.seed", name = "enabled", havingValue = "true")
public class CatalogSeeder {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);

    private final SpecialtyRepository specialties;
    private final SymptomRepository symptoms;
    private final ClinicRepository clinics;
    private final UserRepository users;
    private final DoctorRepository doctors;
    private final Clock clock;

    private int created;
    private int skipped;

    CatalogSeeder(
            SpecialtyRepository specialties,
            SymptomRepository symptoms,
            ClinicRepository clinics,
            UserRepository users,
            DoctorRepository doctors,
            Clock clock) {
        this.specialties = specialties;
        this.symptoms = symptoms;
        this.clinics = clinics;
        this.users = users;
        this.doctors = doctors;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void onApplicationReady() {
        log.warn("medikart.seed.enabled=true: loading the FICTIONAL catalog (development only)");
        SeedReport report = seed();
        log.info("Seed done: {} created, {} already there", report.created(), report.skipped());
    }

    /** Runs the seed once; safe to call again. */
    public synchronized SeedReport seed() {
        created = 0;
        skipped = 0;
        Instant now = clock.instant();

        for (Specialty specialty : CatalogSeedData.specialties()) {
            insertIfAbsent(
                    () -> specialties.existsById(specialty.id()) || specialties.existsByCode(specialty.code()),
                    () -> specialties.insert(specialty));
        }
        for (Symptom symptom : CatalogSeedData.symptoms()) {
            insertIfAbsent(
                    () -> symptoms.existsById(symptom.id()) || symptoms.existsByCode(symptom.code()),
                    () -> symptoms.insert(symptom));
        }
        for (Clinic clinic : CatalogSeedData.clinics(now)) {
            insertIfAbsent(() -> clinics.existsById(clinic.id()), () -> clinics.insert(clinic));
        }
        for (CatalogSeedData.SeedDoctor seedDoctor : CatalogSeedData.doctors()) {
            User user = CatalogSeedData.doctorUser(seedDoctor, now);
            insertIfAbsent(
                    () -> users.existsById(user.id())
                            || users.findByFirebaseUid(user.firebaseUid()).isPresent()
                            || users.existsByEmail(user.email()),
                    () -> users.insert(user));

            Doctor doctor = CatalogSeedData.toDoctor(seedDoctor, now);
            // The doctor belongs to the seed account only: if another account holds that id, skip.
            insertIfAbsent(
                    () -> doctors.existsById(doctor.id())
                            || doctors.existsByUserId(doctor.userId())
                            || !seededAccountExists(user),
                    () -> doctors.insert(doctor));
        }
        return new SeedReport(created, skipped);
    }

    private boolean seededAccountExists(User seedAccount) {
        return users.findById(seedAccount.id())
                .filter(found -> seedAccount.firebaseUid().equals(found.firebaseUid()))
                .isPresent();
    }

    private void insertIfAbsent(BooleanSupplier exists, Runnable insert) {
        if (exists.getAsBoolean()) {
            skipped++;
            return;
        }
        try {
            insert.run();
            created++;
        } catch (DuplicateKeyException e) {
            skipped++; // someone inserted it between the check and the insert
        }
    }
}
