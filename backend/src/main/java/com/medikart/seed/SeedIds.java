package com.medikart.seed;

/**
 * Fixed identifiers of the seed documents. Each one is a valid ObjectId that starts with {@code
 * 5eed} ("seed"), followed by the kind of document and its number: {@code 5eed0003000000000000000a}
 * is the 10th doctor. That is how the seed recognises what it created (and leaves everything else
 * alone), without adding a field that the ERD does not have.
 */
final class SeedIds {

    private static final int SPECIALTY = 1;
    private static final int SYMPTOM = 2;
    private static final int CLINIC = 3;
    private static final int USER = 4;
    private static final int DOCTOR = 5;

    private SeedIds() {}

    static String specialty(int number) {
        return id(SPECIALTY, number);
    }

    static String symptom(int number) {
        return id(SYMPTOM, number);
    }

    static String clinic(int number) {
        return id(CLINIC, number);
    }

    static String doctorUser(int number) {
        return id(USER, number);
    }

    static String doctor(int number) {
        return id(DOCTOR, number);
    }

    private static String id(int kind, int number) {
        return String.format("5eed%04x%016x", kind, number);
    }
}
