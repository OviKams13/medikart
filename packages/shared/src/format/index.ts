import type { Locale } from '../datetime';

/**
 * Fees and ratings, the same on the mobile app and the web dashboard (report §8.9, D1.4-04).
 * Written by hand rather than with `Intl.NumberFormat`: the result must be identical on every
 * Android version and in Node.
 */

const NBSP = ' ';
const GROUP = { fr: NBSP, en: ',' } as const;
const DECIMAL = { fr: ',', en: '.' } as const;

/** `20 USD`, `45 000 CDF` (fr) or `45,000 CDF` (en). Whole units, never split over two lines. */
export function formatFee(fee: { amount: number; currency: string }, locale: Locale): string {
  const digits = String(Math.round(fee.amount));
  const grouped = digits.replace(/\B(?=(\d{3})+(?!\d))/g, GROUP[locale]);
  return `${grouped}${NBSP}${fee.currency}`;
}

/** One decimal: `4,8` (fr), `4.8` (en). */
export function formatRating(rating: number, locale: Locale): string {
  return rating.toFixed(1).replace('.', DECIMAL[locale]);
}
