import {
  getCountryCallingCode,
  parsePhoneNumberFromString,
  validatePhoneNumberLength,
  type CountryCode,
} from 'libphonenumber-js/max';

/**
 * Phone numbers of the login (report EF-03, D1.4-02). libphonenumber-js, "max" metadata: the
 * strict validity rules per country (the "min" set only checks lengths). It is plain JavaScript
 * with no `Intl` use, so it runs on Hermes. The backend does not validate the number itself: it
 * reads it, already verified by Firebase, from the ID token (5.6).
 */

/** DRC, +243: preselected (report EF-03). */
export const DEFAULT_COUNTRY: CountryCode = 'CD';

/**
 * Countries whose numbers can receive the code for now (5.14, decision of Bebe): the DRC only,
 * because SMS delivery is tested and paid for there. Other countries stay in the picker. Add a
 * country here when its delivery is tested.
 */
export const SMS_COUNTRIES: readonly CountryCode[] = ['CD'];

export const canReceiveSms = (country: CountryCode): boolean => SMS_COUNTRIES.includes(country);

export type PhoneInvalidReason = 'tooShort' | 'tooLong' | 'invalid';

export type PhoneInputResult =
  | { status: 'empty' }
  | { status: 'invalid'; reason: PhoneInvalidReason }
  | {
      status: 'valid';
      /** International format with `+` and digits only, e.g. `+243812345678`. */
      e164: string;
      /** The number's own country: differs from the picker when the patient typed `+...`. */
      country: CountryCode;
    };

/** Keeps what a person types in a phone field: digits, `+` and the usual separators. */
export function sanitizePhoneInput(text: string): string {
  return text.replace(/[^\d+\s().-]/g, '');
}

/**
 * Checks what the patient typed and converts it to E.164.
 * With or without the national leading 0 (`0812345678` and `812345678` give the same number),
 * with spaces, dots or dashes. A number typed with its `+code` is read as international.
 */
export function parseLocalNumber(input: string, country: CountryCode): PhoneInputResult {
  const text = sanitizePhoneInput(input).trim();
  if (text.replace(/\D/g, '').length === 0) return { status: 'empty' };

  const parsed = parsePhoneNumberFromString(text, country);
  if (parsed?.isValid() && parsed.country) {
    return { status: 'valid', e164: parsed.number, country: parsed.country };
  }

  switch (validatePhoneNumberLength(text, country)) {
    case 'TOO_SHORT':
      return { status: 'invalid', reason: 'tooShort' };
    case 'TOO_LONG':
      return { status: 'invalid', reason: 'tooLong' };
    default:
      return { status: 'invalid', reason: 'invalid' };
  }
}

/** `+243` for a country code. */
export function dialCodeOf(country: CountryCode): string {
  return `+${getCountryCallingCode(country)}`;
}
