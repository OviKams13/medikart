import { describe, expect, test } from 'vitest';
import { formatFee, formatRating } from './index';

const NBSP = ' ';

describe('formatFee (D1.4-04)', () => {
  test('amount then currency code, never a symbol', () => {
    expect(formatFee({ amount: 20, currency: 'USD' }, 'fr')).toBe(`20${NBSP}USD`);
    expect(formatFee({ amount: 0, currency: 'CDF' }, 'en')).toBe(`0${NBSP}CDF`);
  });

  test('groups thousands as the language writes them, without decimals', () => {
    expect(formatFee({ amount: 45000, currency: 'CDF' }, 'fr')).toBe(`45${NBSP}000${NBSP}CDF`);
    expect(formatFee({ amount: 45000, currency: 'CDF' }, 'en')).toBe(`45,000${NBSP}CDF`);
    expect(formatFee({ amount: 1234567, currency: 'CDF' }, 'en')).toBe(`1,234,567${NBSP}CDF`);
    expect(formatFee({ amount: 999, currency: 'USD' }, 'fr')).toBe(`999${NBSP}USD`);
  });
});

describe('formatRating', () => {
  test('one decimal, with the decimal sign of the language', () => {
    expect(formatRating(4.8, 'fr')).toBe('4,8');
    expect(formatRating(4.8, 'en')).toBe('4.8');
    expect(formatRating(5, 'fr')).toBe('5,0');
    expect(formatRating(4.25, 'en')).toBe('4.3');
  });
});
