package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The text handling of the search (plan 6.8). No database. */
class DoctorQueriesTests {

    @Test
    void escapesTheCharactersThatMeanSomethingInARegex() {
        String typed = "a.b*(c)+[d]?{e}^$|\\";

        assertThat(Pattern.compile("^" + DoctorQueries.escapeRegex(typed))
                        .matcher(typed)
                        .matches())
                .isTrue();
        assertThat(Pattern.compile(DoctorQueries.escapeRegex(".*"))
                        .matcher("abc")
                        .find())
                .isFalse();
    }

    @Test
    void removesTheOperatorsOfTheTextSearch() {
        assertThat(DoctorQueries.textWords("\"mal de tete\"")).isEqualTo("mal de tete");
        assertThat(DoctorQueries.textWords("-toux --fievre")).isEqualTo("toux fievre");
        assertThat(DoctorQueries.textWords("kabongo-ilunga")).isEqualTo("kabongo-ilunga");
        assertThat(DoctorQueries.textWords("\"-\"")).isBlank();
    }
}
