package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.reference.LocalizedLabel;
import com.medikart.reference.Specialty;
import com.medikart.reference.Symptom;
import java.util.List;
import org.junit.jupiter.api.Test;

class DoctorSearchFieldsTests {

    private static final Specialty PEDIATRICS =
            new Specialty("1", "PEDIATRICS", new LocalizedLabel("Pédiatrie", "Pediatrics"), null, true, 1);

    @Test
    void searchNameIsTheNameWithoutAccentsOrCase() {
        DoctorSearchFields fields = DoctorSearchFields.compute("Éloïse Kabeya", PEDIATRICS, List.of());

        assertThat(fields.searchName()).isEqualTo("eloise kabeya");
    }

    @Test
    void keywordsAreTheNameThenFrenchAndEnglishLabelsOfTheSpecialtyAndSymptoms() {
        Symptom fever =
                new Symptom("2", "FEVER", new LocalizedLabel("Fièvre", "Fever"), "🤒", List.of("PEDIATRICS"), true, 1);
        Symptom cough =
                new Symptom("3", "COUGH", new LocalizedLabel("Toux", "Cough"), "😷", List.of("PEDIATRICS"), true, 2);

        DoctorSearchFields fields = DoctorSearchFields.compute("Éloïse Kabeya", PEDIATRICS, List.of(fever, cough));

        assertThat(fields.searchKeywords())
                .containsExactly("eloise kabeya", "pediatrie", "pediatrics", "fievre", "fever", "toux", "cough");
    }

    @Test
    void keywordsHaveNoDuplicates() {
        Symptom same =
                new Symptom("2", "X", new LocalizedLabel("Fièvre", "fièvre"), null, List.of("PEDIATRICS"), true, 1);

        DoctorSearchFields fields = DoctorSearchFields.compute("A B", PEDIATRICS, List.of(same));

        assertThat(fields.searchKeywords()).containsExactly("a b", "pediatrie", "pediatrics", "fievre");
    }
}
