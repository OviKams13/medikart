package com.medikart.reference;

/**
 * A label in both languages of the app (ERD: object {@code {fr, en}}, both required).
 *
 * @param fr French label
 * @param en English label
 */
public record LocalizedLabel(String fr, String en) {

    public LocalizedLabel {
        if (fr == null || fr.isBlank() || en == null || en.isBlank()) {
            throw new IllegalArgumentException("A label needs a French and an English text");
        }
    }
}
