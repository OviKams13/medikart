package com.medikart.doctor;

import java.text.Normalizer;
import java.util.Locale;

/**
 * The text form used by every search field (ERD {@code searchName}, report D1.6-16): lowercase,
 * without accents, single spaces. The prefix search of 6.8 must apply the same function to what
 * the person types, so a query and the stored name always compare in the same form.
 */
public final class SearchText {

    private SearchText() {}

    /**
     * {@code "  Éloïse  Kabongo-Ilunga "} becomes {@code "eloise kabongo-ilunga"}. Accents are
     * removed by decomposing characters (é = e + accent) and dropping the accents; the ligatures
     * œ and æ, which do not decompose, are spelled out. Hyphens and apostrophes are kept. {@code
     * null} gives an empty string.
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String lower = text.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("æ", "ae");
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").replaceAll("\\s+", " ").trim();
    }
}
