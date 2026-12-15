import type { Locale } from '@medikart/shared';
import countryNames from 'i18n-iso-countries';
import en from 'i18n-iso-countries/langs/en.json';
import fr from 'i18n-iso-countries/langs/fr.json';
import { getCountries, type CountryCode } from 'libphonenumber-js/max';
import { DEFAULT_COUNTRY, dialCodeOf } from './phone';

countryNames.registerLocale(en);
countryNames.registerLocale(fr);

export type Country = {
  code: CountryCode;
  /** Display name in the app language. */
  name: string;
  /** `+243`. */
  dialCode: string;
  /** Flag emoji, built from the two letters of the code. */
  flag: string;
};

/** Regional indicator letters: `CD` becomes the flag of the DRC. Decoration only. */
export function flagEmoji(code: string): string {
  return String.fromCodePoint(
    ...[...code.toUpperCase()].map((c) => 0x1f1e6 + c.charCodeAt(0) - 65),
  );
}

/** Lower case without accents, for sorting and searching ("Éthiopie" next to "Egypte"). */
export function normalizeForSearch(text: string): string {
  return text.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

export function toCountry(code: CountryCode, language: Locale): Country | null {
  // Intl.DisplayNames is not available on Hermes: the names come from i18n-iso-countries.
  const name = countryNames.getName(code, language);
  if (!name) return null;
  return { code, name, dialCode: dialCodeOf(code), flag: flagEmoji(code) };
}

/**
 * Every country a number can be typed for: the DRC first (report EF-03), then the others by
 * name in the app language. Codes without an ISO name (such as the Ascension Island prefix) are left out.
 */
export function listCountries(language: Locale): Country[] {
  const all = getCountries()
    .map((code) => toCountry(code, language))
    .filter((country): country is Country => country !== null);
  const rest = all
    .filter((country) => country.code !== DEFAULT_COUNTRY)
    .sort((a, b) => normalizeForSearch(a.name).localeCompare(normalizeForSearch(b.name), language));
  const first = all.find((country) => country.code === DEFAULT_COUNTRY);
  return first ? [first, ...rest] : rest;
}

/** Filters by name or dial code (`congo`, `243`, `+33`). An empty query keeps the whole list. */
export function filterCountries(countries: Country[], query: string): Country[] {
  const text = normalizeForSearch(query.trim());
  if (text.length === 0) return countries;
  const digits = text.replace(/^\+/, '');
  return countries.filter(
    (country) =>
      normalizeForSearch(country.name).includes(text) ||
      (/^\d+$/.test(digits) && country.dialCode.slice(1).startsWith(digits)),
  );
}
