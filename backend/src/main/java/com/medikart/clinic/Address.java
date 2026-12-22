package com.medikart.clinic;

/**
 * Address of a clinic (ERD E6: {@code {line, city, country}}).
 *
 * @param line street or neighbourhood line, may be null
 * @param city defaults to Lubumbashi
 * @param country ISO 3166-1 alpha-2 code, defaults to CD
 */
public record Address(String line, String city, String country) {

    public static final String DEFAULT_CITY = "Lubumbashi";
    public static final String DEFAULT_COUNTRY = "CD";

    public Address {
        city = city == null || city.isBlank() ? DEFAULT_CITY : city;
        country = country == null || country.isBlank() ? DEFAULT_COUNTRY : country;
    }
}
