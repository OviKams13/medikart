package com.medikart.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchTextTests {

    @Test
    void removesAccentsAndCase() {
        assertThat(SearchText.normalize("Éloïse Kabeya")).isEqualTo("eloise kabeya");
        assertThat(SearchText.normalize("Grâce MWAMBA")).isEqualTo("grace mwamba");
        assertThat(SearchText.normalize("Gastro-entérologie")).isEqualTo("gastro-enterologie");
    }

    @Test
    void spellsOutLigatures() {
        assertThat(SearchText.normalize("Cœur")).isEqualTo("coeur");
        assertThat(SearchText.normalize("Œdème")).isEqualTo("oedeme");
    }

    @Test
    void collapsesAndTrimsWhitespace() {
        assertThat(SearchText.normalize("  Jean   Claude\tMutombo \n")).isEqualTo("jean claude mutombo");
    }

    @Test
    void keepsHyphensAndApostrophes() {
        assertThat(SearchText.normalize("Jean-Claude N'Gandu")).isEqualTo("jean-claude n'gandu");
    }

    @Test
    void doesNotDependOnTheJvmLocale() {
        java.util.Locale previous = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR")); // dotted and dotless i
            assertThat(SearchText.normalize("ILUNGA İlunga")).isEqualTo("ilunga ilunga");
        } finally {
            java.util.Locale.setDefault(previous);
        }
    }

    @Test
    void nullAndBlankGiveAnEmptyString() {
        assertThat(SearchText.normalize(null)).isEmpty();
        assertThat(SearchText.normalize("   ")).isEmpty();
    }

    @Test
    void isIdempotent() {
        String once = SearchText.normalize("Éloïse  Œil");
        assertThat(SearchText.normalize(once)).isEqualTo(once);
    }
}
