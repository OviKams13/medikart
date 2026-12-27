package com.medikart.doctor;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Professional profile of a doctor (ERD E7, collection {@code doctors}), with the weekly schedule
 * (E8) and the exceptions (E9). Indexes come from the migrations {@code _0005} and {@code _0006}.
 *
 * <p>Five fields are <b>computed by the backend on every write</b> and never taken from a client
 * (ERD RI-22): {@code searchName}, {@code searchKeywords}, {@code isListed}, {@code updatedAt},
 * and {@code createdAt} when it is missing. {@link DoctorComputedFields} overwrites them whatever
 * the caller put there. {@code patientsCount}, {@code ratingAvg} and {@code reviewsCount} are
 * also system fields, but they come from appointments and reviews (batches 5 and later).
 *
 * @param id internal identifier (ObjectId), {@code null} before the first save
 * @param userId login account of the doctor (ObjectId, unique, role DOCTOR)
 * @param clinicId establishment (ObjectId), may be null
 * @param specialtyCode main specialty, exists in {@code specialties}
 * @param fullName displayed name, 2–80 characters
 * @param searchName {@code fullName} in lowercase, without accents (computed)
 * @param photoUrl https URL, may be null
 * @param about max 2,000 characters, may be null
 * @param yearsExperience 0–70, may be null
 * @param fee consultation fee
 * @param timezone IANA timezone, reference of the schedule
 * @param slotDurationMin slot duration, default 30
 * @param weeklySchedule weekly time ranges, empty until the doctor defines them
 * @param exceptions leave and one-off unavailability
 * @param patientsCount distinct patients with a completed appointment (system)
 * @param ratingAvg 1–5, {@code null} while there is no rating (shown as "New") (system)
 * @param reviewsCount number of ratings received (system)
 * @param searchKeywords name plus French and English labels of the specialty and its symptoms (computed)
 * @param isVerified verified by the administrator
 * @param isActive false hides the doctor
 * @param isListed the only visibility criterion on the patient side (computed)
 * @param invitedAt when the invitation was sent
 * @param firstLoginAt doctor's first login, may be null
 * @param createdAt creation
 * @param updatedAt last modification (computed)
 */
@Document(Doctor.COLLECTION)
public record Doctor(
        @Id String id,
        @Field(targetType = FieldType.OBJECT_ID) String userId,
        @Field(targetType = FieldType.OBJECT_ID) String clinicId,
        String specialtyCode,
        String fullName,
        String searchName,
        String photoUrl,
        String about,
        Integer yearsExperience,
        Money fee,
        String timezone,
        SlotDuration slotDurationMin,
        List<ScheduleRange> weeklySchedule,
        List<ScheduleException> exceptions,
        int patientsCount,
        Double ratingAvg,
        int reviewsCount,
        List<String> searchKeywords,
        boolean isVerified,
        boolean isActive,
        boolean isListed,
        Instant invitedAt,
        Instant firstLoginAt,
        Instant createdAt,
        Instant updatedAt) {

    public static final String COLLECTION = "doctors";

    public Doctor {
        slotDurationMin = slotDurationMin == null ? SlotDuration.DEFAULT : slotDurationMin;
        weeklySchedule = weeklySchedule == null ? List.of() : List.copyOf(weeklySchedule);
        exceptions = exceptions == null ? List.of() : List.copyOf(exceptions);
        searchKeywords = searchKeywords == null ? List.of() : List.copyOf(searchKeywords);
    }

    /**
     * A new doctor from the fields an administrator may set (the input of RI-22). The computed
     * fields start empty and are filled in when the document is saved. The schedule belongs to the
     * doctor, not to the administrator: see {@link #withSchedule}.
     */
    public static Doctor create(
            String userId,
            String clinicId,
            String specialtyCode,
            String fullName,
            String photoUrl,
            String about,
            Integer yearsExperience,
            Money fee,
            String timezone,
            SlotDuration slotDurationMin,
            boolean isVerified,
            boolean isActive,
            Instant invitedAt) {
        return new Doctor(
                null,
                userId,
                clinicId,
                specialtyCode,
                fullName,
                null,
                photoUrl,
                about,
                yearsExperience,
                fee,
                timezone,
                slotDurationMin,
                List.of(),
                List.of(),
                0,
                null,
                0,
                List.of(),
                isVerified,
                isActive,
                false,
                invitedAt,
                null,
                null,
                null);
    }

    /** The same doctor with a fixed identifier (seed data and tests). */
    public Doctor withId(String newId) {
        return new Doctor(
                newId,
                userId,
                clinicId,
                specialtyCode,
                fullName,
                searchName,
                photoUrl,
                about,
                yearsExperience,
                fee,
                timezone,
                slotDurationMin,
                weeklySchedule,
                exceptions,
                patientsCount,
                ratingAvg,
                reviewsCount,
                searchKeywords,
                isVerified,
                isActive,
                isListed,
                invitedAt,
                firstLoginAt,
                createdAt,
                updatedAt);
    }

    /** The same doctor with this weekly schedule and these exceptions. */
    public Doctor withSchedule(List<ScheduleRange> ranges, List<ScheduleException> leave) {
        return new Doctor(
                id,
                userId,
                clinicId,
                specialtyCode,
                fullName,
                searchName,
                photoUrl,
                about,
                yearsExperience,
                fee,
                timezone,
                slotDurationMin,
                ranges,
                leave,
                patientsCount,
                ratingAvg,
                reviewsCount,
                searchKeywords,
                isVerified,
                isActive,
                isListed,
                invitedAt,
                firstLoginAt,
                createdAt,
                updatedAt);
    }
}
