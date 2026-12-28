package com.medikart.seed;

import com.medikart.clinic.Address;
import com.medikart.clinic.Clinic;
import com.medikart.doctor.Currency;
import com.medikart.doctor.Doctor;
import com.medikart.doctor.Money;
import com.medikart.doctor.ScheduleDay;
import com.medikart.doctor.ScheduleRange;
import com.medikart.doctor.SlotDuration;
import com.medikart.user.AuthProvider;
import com.medikart.user.User;
import com.medikart.user.UserLocale;
import com.medikart.user.UserRole;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;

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
 *       domain reserved by RFC 2606 that can never be registered, so no mailbox can exist;
 *   <li>weekly schedules are invented. No leave: a fixed date would soon be in the past.
 * </ul>
 *
 * The specialties and symptoms the doctors refer to are not seed data: the migration {@code
 * _0007} creates them in every environment.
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

    /** Five invented clinics in real Lubumbashi neighbourhoods. */
    static List<Clinic> clinics(Instant now) {
        return List.of(
                clinic(1, "Clinique Lumina du Katanga", "Quartier Golf", now),
                clinic(2, "Centre Médical Horizon Kisanga", "Quartier Bel-Air", now),
                clinic(3, "Polyclinique Les Mandarins", "Quartier Makutano", now),
                clinic(4, "Cabinet Médical Nzuri Santé", "Quartier Kenya", now),
                clinic(5, "Centre Médical Alizé", "Quartier Kamalondo", now));
    }

    /**
     * 16 doctors: 13 visible, one waiting for verification, one deactivated, and one verified and
     * active but without any schedule (hidden by the rule of ERD D1.6-06).
     */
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
                        "Compte désactivé : ne doit pas apparaître dans l'application."),
                doctor(
                        16,
                        "Gloria Mbuyi Kanku",
                        "DERMATOLOGY",
                        4,
                        2,
                        usd(25),
                        SlotDuration.MIN_30,
                        true,
                        true,
                        "Vérifiée et active mais sans horaire : ne doit pas apparaître dans l'application."));
    }

    /**
     * The weekly schedule of a seeded doctor, empty for doctor 16. Every range lasts 3 hours, a
     * multiple of every slot duration of the ERD. The hidden doctors 14 and 15 have one too, so
     * that only their flag hides them.
     */
    static List<ScheduleRange> scheduleOf(int number) {
        return switch (number) {
            case 16 -> List.of();
            // specialists with long slots: two full days and Saturday morning
            case 5, 9 -> week(List.of(ScheduleDay.TUE, ScheduleDay.THU), "09:00", "14:00", ScheduleDay.SAT);
            default ->
                number % 2 == 0
                        ? week(
                                List.of(ScheduleDay.MON, ScheduleDay.WED, ScheduleDay.FRI),
                                "08:00",
                                "13:00",
                                ScheduleDay.SAT)
                        : week(
                                List.of(
                                        ScheduleDay.MON,
                                        ScheduleDay.TUE,
                                        ScheduleDay.WED,
                                        ScheduleDay.THU,
                                        ScheduleDay.FRI),
                                "09:00",
                                "14:00",
                                null);
        };
    }

    /** Morning and afternoon on each of {@code days}, plus one morning on {@code halfDay}. */
    private static List<ScheduleRange> week(
            List<ScheduleDay> days, String morning, String afternoon, ScheduleDay halfDay) {
        Stream<ScheduleRange> full =
                days.stream().flatMap(day -> Stream.of(threeHours(day, morning), threeHours(day, afternoon)));
        Stream<ScheduleRange> half = halfDay == null ? Stream.empty() : Stream.of(threeHours(halfDay, morning));
        return Stream.concat(full, half).toList();
    }

    private static ScheduleRange threeHours(ScheduleDay day, String from) {
        LocalTime start = LocalTime.parse(from);
        return new ScheduleRange(day, start, start.plusHours(3));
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
                .withId(SeedIds.doctor(doctor.number()))
                .withSchedule(scheduleOf(doctor.number()), List.of());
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
