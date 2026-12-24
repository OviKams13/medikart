package com.medikart.common.i18n;

import java.util.Locale;

/**
 * The language of the texts the server translates (reference data, report §10.1: {@code
 * Accept-Language}). French unless the client prefers English.
 */
public enum ApiLanguage {
    FR,
    EN;

    /**
     * Reads an {@code Accept-Language} header: the first French or English range by weight wins.
     * No header, another language only, or an unreadable header give French.
     */
    public static ApiLanguage from(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return FR;
        }
        try {
            for (Locale.LanguageRange range : Locale.LanguageRange.parse(acceptLanguage)) {
                String tag = range.getRange();
                if (range.getWeight() <= 0) {
                    continue;
                }
                if (tag.equals("en") || tag.startsWith("en-")) {
                    return EN;
                }
                if (tag.equals("fr") || tag.startsWith("fr-")) {
                    return FR;
                }
            }
        } catch (IllegalArgumentException e) {
            return FR;
        }
        return FR;
    }
}
