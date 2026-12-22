package com.medikart.doctor;

import com.medikart.reference.Specialty;
import com.medikart.reference.Symptom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The search fields of a doctor (ERD E7), computed from the name, the specialty and the symptoms
 * related to that specialty. Pure function: no database, no clock.
 *
 * @param searchName the full name in search form: the target of the prefix search
 * @param searchKeywords the name, then the French and English label of the specialty, then the
 *     French and English label of each related symptom; search form, no duplicates, in this order
 */
record DoctorSearchFields(String searchName, List<String> searchKeywords) {

    static DoctorSearchFields compute(String fullName, Specialty specialty, List<Symptom> relatedSymptoms) {
        String searchName = SearchText.normalize(fullName);
        Set<String> keywords = new LinkedHashSet<>();
        keywords.add(searchName);
        keywords.add(SearchText.normalize(specialty.label().fr()));
        keywords.add(SearchText.normalize(specialty.label().en()));
        for (Symptom symptom : relatedSymptoms) {
            keywords.add(SearchText.normalize(symptom.label().fr()));
            keywords.add(SearchText.normalize(symptom.label().en()));
        }
        keywords.remove("");
        return new DoctorSearchFields(searchName, List.copyOf(keywords));
    }
}
