package com.medikart.seed;

import com.medikart.clinic.Address;
import com.medikart.clinic.Clinic;
import com.medikart.doctor.Currency;
import com.medikart.doctor.Doctor;
import com.medikart.doctor.Money;
import com.medikart.doctor.SlotDuration;
import com.medikart.reference.LocalizedLabel;
import com.medikart.reference.Specialty;
import com.medikart.reference.Symptom;
import com.medikart.user.AuthProvider;
import com.medikart.user.User;
import com.medikart.user.UserLocale;
import com.medikart.user.UserRole;
import java.time.Instant;
import java.util.List;

/**
 * The seed content (plan 6.5). <b>Everything here is invented</b>, except the neighbourhoods and
 * the medical specialties:
 *
 * <ul>
 *   <li>doctor names are made up from common Katanga family names and French first names; any
 *       match with a real person is a coincidence;
 *   <li>clinic names are invented; an address is a neighbourhood only, never a street or a number;
 *   <li>no photo (the app shows initials), no phone number anywhere (the ERD allows none), and
 *       the only emails are {@code seed.doctorNN@medikart.example}: {@code .example} is a top-level
 *       domain reserved by RFC 2606 that can never be registered, so no mailbox can exist.
 * </ul>
 *
 * Specialties and symptoms are the initial reference data of ERD §3 (E3, E4).
 */
final class CatalogSeedData {

    static final String DOCTOR_EMAIL_DOMAIN = "medikart.example";
    static final String FIREBASE_UID_PREFIX = "seed:doctor:";

    private CatalogSeedData() {}

    record SeedDoctor(
            int number,
            String fullName,
            String specialtyCode,
            Integer clinicNumber,
            int yearsExperience,
            Money fee,
            SlotDuration slot,
            boolean verified,
            boolean active,
            String about) {}

    static List<Specialty> specialties() {
        return List.of(
                specialty(1, "GENERAL_MEDICINE", "Médecine générale", "General medicine", "stethoscope"),
                specialty(2, "PULMONOLOGY", "Pneumologie", "Pulmonology", "lungs"),
                specialty(3, "NEUROLOGY", "Neurologie", "Neurology", "brain"),
                specialty(4, "GASTROENTEROLOGY", "Gastro-entérologie", "Gastroenterology", "stomach"),
                specialty(5, "DERMATOLOGY", "Dermatologie", "Dermatology", "skin"),
                specialty(6, "PEDIATRICS", "Pédiatrie", "Pediatrics", "baby"),
                specialty(7, "GYNECOLOGY", "Gynécologie", "Gynecology", "female"),
                specialty(8, "CARDIOLOGY", "Cardiologie", "Cardiology", "heart"),
                specialty(9, "DENTISTRY", "Dentisterie", "Dentistry", "tooth"),
                specialty(10, "OPHTHALMOLOGY", "Ophtalmologie", "Ophthalmology", "eye"));
    }

    static List<Symptom> symptoms() {
        return List.of(
                symptom(1, "FEVER", "Fièvre", "Fever", "🤒", "GENERAL_MEDICINE"),
                symptom(2, "COUGH", "Toux", "Cough", "😷", "GENERAL_MEDICINE", "PULMONOLOGY"),
                symptom(3, "HEADACHE", "Mal de tête", "Headache", "🤕", "GENERAL_MEDICINE", "NEUROLOGY"),
                symptom(4, "NAUSEA", "Nausées", "Nausea", "🤢", "GENERAL_MEDICINE", "GASTROENTEROLOGY"));
    }

    /** Five invented clinics in real Lubumbashi neighbourhoods. */
    static List<Clinic> clinics(Instant now) {
        return List.of(
                clinic(1, "Clinique Lumina du Katanga", "Quartier Golf", now),
                clinic(2, "Centre Médical Horizon Kisanga", "Quartier Bel-Air", now),
                clinic(3, "Polyclinique Les Mandarins", "Quartier Makutano", now),
                clinic(4, "Cabinet Médical Nzuri Santé", "Quartier Kenya", now),
                clinic(5, "Centre Médical Alizé", "Quartier Kamalondo", now));
    }

    /** 15 doctors: 13 visible, one waiting for verification and one deactivated. */
    static List<SeedDoctor> doctors() {
        return List.of(
                doctor(
                        1,
                        "Grâce Mwamba Kalenga",
                        "GENERAL_MEDICINE",
                        1,
                        8,
                        usd(20),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Médecin généraliste, elle suit les adultes et les familles : fièvres, infections courantes, suivi de la tension."),
                doctor(
                        2,
                        "Dieudonné Ilunga Banza",
                        "GENERAL_MEDICINE",
                        2,
                        15,
                        usd(25),
                        SlotDuration.MIN_20,
                        true,
                        true,
                        "Quinze ans de médecine générale. Consultations de première intention et orientation vers les spécialistes."),
                doctor(
                        3,
                        "Prisca Kasongo Mutombo",
                        "PEDIATRICS",
                        1,
                        11,
                        usd(30),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Pédiatre : suivi des nourrissons, vaccinations, fièvres et toux de l'enfant."),
                doctor(
                        4,
                        "Olivier Ngoy Kyungu",
                        "PULMONOLOGY",
                        2,
                        14,
                        usd(35),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Pneumologue : toux persistante, asthme, difficultés à respirer."),
                doctor(
                        5,
                        "Espérance Tshibangu Mulumba",
                        "NEUROLOGY",
                        3,
                        18,
                        usd(45),
                        SlotDuration.MIN_45,
                        true,
                        true,
                        "Neurologue : maux de tête, migraines, vertiges et troubles du sommeil."),
                doctor(
                        6,
                        "Rodrigue Kapend Lumbala",
                        "GASTROENTEROLOGY",
                        3,
                        9,
                        usd(30),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Gastro-entérologue : nausées, douleurs d'estomac, troubles digestifs."),
                doctor(
                        7,
                        "Nadège Mukendi Kazadi",
                        "DERMATOLOGY",
                        4,
                        7,
                        usd(25),
                        SlotDuration.MIN_20,
                        true,
                        true,
                        "Dermatologue : maladies de la peau, allergies cutanées, soins de l'acné."),
                doctor(
                        8,
                        "Mireille Numbi Kitenge",
                        "GYNECOLOGY",
                        1,
                        16,
                        usd(40),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Gynécologue : suivi de grossesse, consultations prénatales et santé de la femme."),
                doctor(
                        9,
                        "Josué Kabongo Mwila",
                        "CARDIOLOGY",
                        5,
                        20,
                        usd(50),
                        SlotDuration.MIN_45,
                        true,
                        true,
                        "Cardiologue : tension artérielle, douleurs de poitrine, suivi du cœur."),
                doctor(
                        10,
                        "Sandrine Mpanga Tshimanga",
                        "DENTISTRY",
                        4,
                        6,
                        new Money(60000, Currency.CDF),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Chirurgien-dentiste : détartrage, soins des caries, urgences dentaires."),
                doctor(
                        11,
                        "Fabrice Lukusa Kalala",
                        "OPHTHALMOLOGY",
                        5,
                        12,
                        usd(40),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Ophtalmologue : troubles de la vue, yeux rouges, lunettes."),
                doctor(
                        12,
                        "Éloïse Kabeya Mutamba",
                        "PEDIATRICS",
                        4,
                        4,
                        usd(20),
                        SlotDuration.MIN_20,
                        true,
                        true,
                        "Pédiatre, jeune praticienne : consultations de l'enfant et conseils aux parents."),
                doctor(
                        13,
                        "Chantal Mwenze Kisimba",
                        "GENERAL_MEDICINE",
                        null,
                        5,
                        new Money(45000, Currency.CDF),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Médecin généraliste indépendante, sans clinique : consultations à distance."),
                doctor(
                        14,
                        "Patrick Ngandu Tshite",
                        "NEUROLOGY",
                        3,
                        3,
                        usd(35),
                        SlotDuration.MIN_30,
                        false,
                        true,
                        "En attente de vérification par l'administrateur : ne doit pas apparaître dans l'application."),
                doctor(
                        15,
                        "Christelle Banza Mwanza",
                        "CARDIOLOGY",
                        5,
                        10,
                        usd(45),
                        SlotDuration.MIN_30,
                        true,
                        false,
                        "Compte désactivé : ne doit pas apparaître dans l'application."));
    }

    /** The placeholder account of a seeded doctor: nobody can sign in with it (see the explanations). */
    static User doctorUser(SeedDoctor doctor, Instant now) {
        String number = String.format("%02d", doctor.number());
        return new User(
                SeedIds.doctorUser(doctor.number()),
                FIREBASE_UID_PREFIX + number,
                UserRole.DOCTOR,
                null,
                "seed.doctor" + number + "@" + DOCTOR_EMAIL_DOMAIN,
                doctor.fullName(),
                null,
                List.of(AuthProvider.PASSWORD),
                UserLocale.FR,
                Clinic.DEFAULT_TIMEZONE,
                true,
                List.of(),
                now,
                now,
                null,
                null,
                null);
    }

    static Doctor toDoctor(SeedDoctor doctor, Instant now) {
        return Doctor.create(
                        SeedIds.doctorUser(doctor.number()),
                        doctor.clinicNumber() == null ? null : SeedIds.clinic(doctor.clinicNumber()),
                        doctor.specialtyCode(),
                        doctor.fullName(),
                        null,
                        doctor.about(),
                        doctor.yearsExperience(),
                        doctor.fee(),
                        Clinic.DEFAULT_TIMEZONE,
                        doctor.slot(),
                        doctor.verified(),
                        doctor.active(),
                        now)
                .withId(SeedIds.doctor(doctor.number()));
    }

    private static Specialty specialty(int number, String code, String fr, String en, String icon) {
        return new Specialty(SeedIds.specialty(number), code, new LocalizedLabel(fr, en), icon, true, number);
    }

    private static Symptom symptom(int number, String code, String fr, String en, String emoji, String... specialties) {
        return new Symptom(
                SeedIds.symptom(number), code, new LocalizedLabel(fr, en), emoji, List.of(specialties), true, number);
    }

    private static Clinic clinic(int number, String name, String line, Instant now) {
        return new Clinic(
                SeedIds.clinic(number),
                name,
                new Address(line, null, null),
                null,
                Clinic.DEFAULT_TIMEZONE,
                true,
                now,
                now);
    }

    private static SeedDoctor doctor(
            int number,
            String fullName,
            String specialtyCode,
            Integer clinicNumber,
            int years,
            Money fee,
            SlotDuration slot,
            boolean verified,
            boolean active,
            String about) {
        return new SeedDoctor(number, fullName, specialtyCode, clinicNumber, years, fee, slot, verified, active, about);
    }

    private static Money usd(int amount) {
        return new Money(amount, Currency.USD);
    }
}
