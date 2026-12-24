package com.medikart.common.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

/** Which language an {@code Accept-Language} header asks for (report §10.1). No database. */
class ApiLanguageTests {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
            delimiter = '|',
            value = {
                "en | EN",
                "en-GB | EN",
                "fr | FR",
                "fr-CD | FR",
                "en;q=0.5, fr;q=0.9 | FR",
                "fr;q=0.2, en;q=0.8 | EN",
                "sw, en | EN",
                "en;q=0 | FR",
                "sw | FR",
                "* | FR",
                "!!! | FR",
            })
    void readsTheHeader(String header, ApiLanguage expected) {
        assertThat(ApiLanguage.from(header)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void frenchWithoutAHeader(String header) {
        assertThat(ApiLanguage.from(header)).isEqualTo(ApiLanguage.FR);
    }
}
