package com.medikart.doctor;

import com.medikart.clinic.Clinic;
import com.medikart.clinic.ClinicRepository;
import com.medikart.common.error.ApiException;
import com.medikart.common.error.ErrorCode;
import com.medikart.common.error.FieldDetail;
import com.medikart.common.i18n.ApiLanguage;
import com.medikart.common.web.PageResponse;
import com.medikart.reference.Specialty;
import com.medikart.reference.SpecialtyRepository;
import com.medikart.reference.Symptom;
import com.medikart.reference.SymptomRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

/** What patients see of the doctors: list, search and profile (plan 6.8). */
@Service
class DoctorCatalogService {

    static final int MIN_QUERY_LENGTH = 2;

    private final DoctorQueries queries;
    private final DoctorRepository doctors;
    private final SpecialtyRepository specialties;
    private final SymptomRepository symptoms;
    private final ClinicRepository clinics;

    DoctorCatalogService(
            DoctorQueries queries,
            DoctorRepository doctors,
            SpecialtyRepository specialties,
            SymptomRepository symptoms,
            ClinicRepository clinics) {
        this.queries = queries;
        this.doctors = doctors;
        this.specialties = specialties;
        this.symptoms = symptoms;
        this.clinics = clinics;
    }

    /**
     * Listed doctors in "Top" order. {@code symptom} restricts to the specialties related to it,
     * {@code specialty} to that one; both together give the intersection. A code that matches no
     * active symptom gives an empty list (the chip may have just been deactivated).
     */
    PageResponse<DoctorSummaryResponse> list(
            String symptom, String specialty, int page, int size, ApiLanguage language) {
        List<String> codes = null;
        if (symptom != null) {
            codes = symptoms.findByCode(symptom)
                    .filter(Symptom::isActive)
                    .map(Symptom::specialtyCodes)
                    .orElse(List.of());
        }
        if (specialty != null) {
            codes = codes == null
                    ? List.of(specialty)
                    : codes.stream().filter(specialty::equals).toList();
        }
        return toPage(queries.listed(codes, (long) page * size, size + 1), page, size, language);
    }

    /** Search by name prefix, then by specialty and symptom words (EF-10). */
    PageResponse<DoctorSummaryResponse> search(String typed, int page, int size, ApiLanguage language) {
        String query = SearchText.normalize(typed);
        if (query.length() < MIN_QUERY_LENGTH) {
            throw new ApiException(
                    ErrorCode.QUERY_TOO_SHORT,
                    "A search needs at least " + MIN_QUERY_LENGTH + " characters",
                    List.of(new FieldDetail("q", "At least " + MIN_QUERY_LENGTH + " characters")));
        }
        return toPage(queries.search(query, (long) page * size, size + 1), page, size, language);
    }

    /** A doctor who is not listed does not exist for a patient: 404, like an unknown id. */
    Doctor listedDoctor(String id) {
        return (ObjectId.isValid(id) ? doctors.findById(id) : Optional.<Doctor>empty())
                .filter(Doctor::isListed)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Doctor not found"));
    }

    DoctorProfileResponse profile(String id, ApiLanguage language) {
        Doctor doctor = listedDoctor(id);
        Clinic clinic = doctor.clinicId() == null
                ? null
                : clinics.findById(doctor.clinicId()).filter(Clinic::isActive).orElse(null);
        return new DoctorProfileResponse(
                doctor.id(),
                doctor.fullName(),
                specialtyRef(doctor.specialtyCode(), specialtiesByCode(), language),
                clinic == null ? null : ClinicResponse.of(clinic),
                doctor.photoUrl(),
                doctor.about(),
                doctor.yearsExperience(),
                doctor.fee(),
                doctor.timezone(),
                doctor.slotDurationMin().minutes(),
                doctor.patientsCount(),
                doctor.ratingAvg(),
                doctor.reviewsCount());
    }

    private PageResponse<DoctorSummaryResponse> toPage(List<Doctor> fetched, int page, int size, ApiLanguage language) {
        Map<String, Specialty> specialtyByCode = specialtiesByCode();
        List<String> clinicIds = fetched.stream()
                .map(Doctor::clinicId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, Clinic> clinicById = clinics.findAllById(clinicIds).stream()
                .filter(Clinic::isActive)
                .collect(Collectors.toMap(Clinic::id, Function.identity()));
        List<DoctorSummaryResponse> cards = new ArrayList<>();
        for (Doctor doctor : fetched) {
            Clinic clinic = doctor.clinicId() == null ? null : clinicById.get(doctor.clinicId());
            cards.add(new DoctorSummaryResponse(
                    doctor.id(),
                    doctor.fullName(),
                    specialtyRef(doctor.specialtyCode(), specialtyByCode, language),
                    clinic == null ? null : clinic.name(),
                    doctor.photoUrl(),
                    doctor.yearsExperience(),
                    doctor.ratingAvg(),
                    doctor.reviewsCount(),
                    doctor.fee()));
        }
        return PageResponse.of(cards, page, size);
    }

    private Map<String, Specialty> specialtiesByCode() {
        return specialties.findAll().stream().collect(Collectors.toMap(Specialty::code, Function.identity()));
    }

    /** A specialty that has disappeared shows its code rather than failing the whole page. */
    private static SpecialtyRef specialtyRef(String code, Map<String, Specialty> byCode, ApiLanguage language) {
        Specialty specialty = byCode.get(code);
        return new SpecialtyRef(
                code, specialty == null ? code : specialty.label().in(language));
    }
}
