import { filterCountries, flagEmoji, listCountries, normalizeForSearch } from './countries';
import {
  canReceiveSms,
  DEFAULT_COUNTRY,
  dialCodeOf,
  parseLocalNumber,
  sanitizePhoneInput,
  SMS_COUNTRIES,
} from './phone';

describe('parseLocalNumber (EF-03, D1.4-02)', () => {
  test('DRC is the default country, +243', () => {
    expect(DEFAULT_COUNTRY).toBe('CD');
    expect(dialCodeOf('CD')).toBe('+243');
  });

  test.each([
    ['0812345678', '+243812345678'], // initial 0
    ['812345678', '+243812345678'], // without it
    ['081 234 5678', '+243812345678'], // spaces
    ['081-234-5678', '+243812345678'], // dashes
    ['(081) 234.5678', '+243812345678'], // other separators
    ['0990000001', '+243990000001'],
  ])('DRC %s becomes %s', (typed, e164) => {
    expect(parseLocalNumber(typed, 'CD')).toEqual({ status: 'valid', e164, country: 'CD' });
  });

  test('the three Firebase test numbers of dev and staging are valid DRC numbers', () => {
    for (const n of ['990000001', '990000002', '990000003']) {
      expect(parseLocalNumber(n, 'CD')).toMatchObject({ status: 'valid', e164: `+243${n}` });
    }
  });

  test('another country: its own rules and its own code', () => {
    expect(parseLocalNumber('06 12 34 56 78', 'FR')).toEqual({
      status: 'valid',
      e164: '+33612345678',
      country: 'FR',
    });
  });

  test('a number typed with its +code is read as international, even when the picker says DRC', () => {
    expect(parseLocalNumber('+33 6 12 34 56 78', 'CD')).toEqual({
      status: 'valid',
      e164: '+33612345678',
      country: 'FR',
    });
    expect(parseLocalNumber('+243 81 234 5678', 'CD')).toMatchObject({ e164: '+243812345678' });
    expect(parseLocalNumber('00243812345678', 'CD')).toMatchObject({ e164: '+243812345678' });
  });

  test('nothing, or only separators: empty', () => {
    for (const typed of ['', '   ', '+', '- . ()']) {
      expect(parseLocalNumber(typed, 'CD')).toEqual({ status: 'empty' });
    }
  });

  test('too short, too long, and valid length but not a real number', () => {
    expect(parseLocalNumber('0812', 'CD')).toEqual({ status: 'invalid', reason: 'tooShort' });
    expect(parseLocalNumber('08123456789012', 'CD')).toEqual({
      status: 'invalid',
      reason: 'tooLong',
    });
    expect(parseLocalNumber('0112345678', 'CD')).toEqual({ status: 'invalid', reason: 'invalid' });
  });

  test('letters are not part of a number', () => {
    expect(sanitizePhoneInput('0 81 abc 234-5678')).toBe('0 81  234-5678');
    expect(sanitizePhoneInput('+243 (0)81.2')).toBe('+243 (0)81.2');
    expect(sanitizePhoneInput('٠٨١')).toBe(''); // other digit scripts are dropped
  });

  test('works with Hermes-like limits: no Intl needed to parse and validate', () => {
    const original = globalThis.Intl;
    // @ts-expect-error simulating an engine without Intl
    globalThis.Intl = undefined;
    try {
      expect(parseLocalNumber('0812345678', 'CD')).toMatchObject({ status: 'valid' });
    } finally {
      globalThis.Intl = original;
    }
  });
});

describe('countries', () => {
  test('the DRC comes first, then the others by name, in each language', () => {
    for (const language of ['fr', 'en'] as const) {
      const list = listCountries(language);
      expect(list[0]).toMatchObject({ code: 'CD', dialCode: '+243' });
      const rest = list.slice(1).map((c) => normalizeForSearch(c.name));
      expect(rest).toEqual([...rest].sort((a, b) => a.localeCompare(b, language)));
      expect(new Set(list.map((c) => c.code)).size).toBe(list.length);
    }
  });

  test('names follow the app language (no Intl.DisplayNames on Hermes)', () => {
    expect(listCountries('fr')[0].name).toBe('République démocratique du Congo');
    expect(listCountries('en')[0].name).toBe('Democratic Republic of the Congo');
    expect(listCountries('fr').find((c) => c.code === 'FR')?.name).toBe('France');
    expect(listCountries('en').find((c) => c.code === 'CG')?.name).toMatch(/Congo/);
  });

  test('every country has a name, a +code and a flag; the two Congos are told apart', () => {
    const list = listCountries('en');
    expect(list.length).toBeGreaterThan(200);
    for (const country of list) {
      expect(country.name.length).toBeGreaterThan(1);
      expect(country.dialCode).toMatch(/^\+\d{1,4}$/);
      expect(country.flag).toHaveLength(4); // two regional indicator symbols
    }
    expect(list.find((c) => c.code === 'CG')?.dialCode).toBe('+242');
    expect(list.find((c) => c.code === 'CD')?.dialCode).toBe('+243');
  });

  test('flag emoji is built from the letters of the code', () => {
    expect(flagEmoji('CD')).toBe('🇨🇩');
    expect(flagEmoji('fr')).toBe('🇫🇷');
  });

  test('search by name (accents and case ignored) and by dial code', () => {
    const list = listCountries('fr');
    expect(filterCountries(list, '').length).toBe(list.length);
    const congo = filterCountries(list, 'CONGO').map((c) => c.code);
    expect(congo).toEqual(expect.arrayContaining(['CD', 'CG']));
    expect(filterCountries(list, 'cote').map((c) => c.code)).toContain('CI'); // Côte d'Ivoire
    expect(filterCountries(list, '+243').map((c) => c.code)).toContain('CD');
    const byCode = filterCountries(list, '243');
    expect(byCode.map((c) => c.code)).toEqual(['CD']);
    expect(filterCountries(list, '+4').every((c) => c.dialCode.startsWith('+4'))).toBe(true);
    expect(filterCountries(list, 'zzzz')).toEqual([]);
  });
});

describe('countries that can receive the code (5.14)', () => {
  test('only the DRC for now; the picker still lists the others', () => {
    expect(SMS_COUNTRIES).toEqual(['CD']);
    expect(canReceiveSms('CD')).toBe(true);
    for (const other of ['CG', 'FR', 'BE', 'US', 'RW'] as const) {
      expect(canReceiveSms(other)).toBe(false);
    }
    expect(listCountries('fr').map((c) => c.code)).toEqual(expect.arrayContaining(['FR', 'CG']));
  });
});
