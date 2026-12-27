package com.medikart.doctor;

import com.medikart.reference.Specialty;
import com.medikart.reference.SpecialtyRepository;
import com.medikart.reference.Symptom;
import com.medikart.reference.SymptomRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.mongodb.core.mapping.event.BeforeConvertCallback;
import org.springframework.stereotype.Component;

/**
 * Computes the system fields of a doctor just before every write (plan 6.6, ERD E7 and RI-22).
 *
 * <p>Any {@code save} or {@code insert} of a {@link Doctor} passes here: the administrator
 * service, the seed, a test. Whatever {@code searchName}, {@code searchKeywords}, {@code
 * isListed} or {@code updatedAt} the caller put in the object is replaced; a client never sends
 * them (the input objects of the API do not have them). The same rule applies to the seed.
 *
 * <ul>
 *   <li>{@code searchName}, {@code searchKeywords}: {@link DoctorSearchFields}, from the name, the
 *       specialty and the symptoms related to it (French and English, no accents, no case);
 *   <li>{@code isListed}: {@code isVerified AND isActive AND at least one weekly time range} (ERD
 *       D1.6-06, restored at batch 3; the doctors stored before are recomputed by {@code
 *       _0009});
 *   <li>{@code updatedAt}: now; {@code createdAt}: now if missing (server clock).
 * </ul>
 *
 * <p>An unknown specialty code is refused (RI-16). The keywords are computed from the reference
 * data as it is at the write: renaming a specialty or a symptom does not refresh the doctors
 * already stored (the administrator tools of batch 7 will have to).
 */
@Component
class DoctorComputedFields implements BeforeConvertCallback<Doctor> {

    // Looked up when a doctor is saved, not when the bean is built: the repositories need the
    // MongoTemplate, which needs this callback (a cycle otherwise).
    private final ObjectProvider<SpecialtyRepository> specialties;
    private final ObjectProvider<SymptomRepository> symptoms;
    private final Clock clock;

    DoctorComputedFields(
            ObjectProvider<SpecialtyRepository> specialties, ObjectProvider<SymptomRepository> symptoms, Clock clock) {
        this.specialties = specialties;
        this.symptoms = symptoms;
        this.clock = clock;
    }

    @Override
    public Doctor onBeforeConvert(Doctor doctor, String collection) {
        Specialty specialty = specialties
                .getObject()
                .findByCode(doctor.specialtyCode())
                .orElseThrow(() -> new IllegalArgumentException("Unknown specialty code: " + doctor.specialtyCode()));
        List<Symptom> related = symptoms.getObject().findBySpecialtyCodesContaining(specialty.code()).stream()
                .sorted(Comparator.comparingInt(Symptom::sortOrder))
                .toList();
        DoctorSearchFields fields = DoctorSearchFields.compute(doctor.fullName(), specialty, related);
        Instant now = clock.instant();
        return new Doctor(
                doctor.id(),
                doctor.userId(),
                doctor.clinicId(),
                doctor.specialtyCode(),
                doctor.fullName(),
                fields.searchName(),
                doctor.photoUrl(),
                doctor.about(),
                doctor.yearsExperience(),
                doctor.fee(),
                doctor.timezone(),
                doctor.slotDurationMin(),
                doctor.weeklySchedule(),
                doctor.exceptions(),
                doctor.patientsCount(),
                doctor.ratingAvg(),
                doctor.reviewsCount(),
                fields.searchKeywords(),
                doctor.isVerified(),
                doctor.isActive(),
                doctor.isVerified()
                        && doctor.isActive()
                        && !doctor.weeklySchedule().isEmpty(),
                doctor.invitedAt(),
                doctor.firstLoginAt(),
                doctor.createdAt() == null ? now : doctor.createdAt(),
                now);
    }
}
