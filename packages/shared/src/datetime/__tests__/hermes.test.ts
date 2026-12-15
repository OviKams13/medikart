// Regression: "Invalid Date" on Hermes (found on the Android emulator, 2026-12-15).
// The dayjs timezone plugin read `toLocaleString('en-US')` text back with `new Date(text)`, which
// Hermes cannot parse. Node can, so the other tests passed. These tests make Node behave like
// Hermes (no parsing of non-ISO text, no `formatToParts`) and check the module still works.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  formatLongDate,
  formatTime,
  formatTimeWithDoctorTime,
  localToInstant,
  toLocalDate,
} from '..';

const RealDate = Date;
const ISO = /^\d{4}-\d{2}-\d{2}(T\d{2}:\d{2}(:\d{2}(\.\d{1,9})?)?(Z|[+-]\d{2}:\d{2})?)?$/;

/** A Date that, like Hermes, only parses ISO text. */
class HermesLikeDate extends RealDate {
  constructor(...args: unknown[]) {
    if (args.length === 1 && typeof args[0] === 'string' && !ISO.test(args[0])) {
      super(NaN);
    } else {
      // @ts-expect-error spreading unknown constructor arguments
      super(...args);
    }
  }
}

beforeEach(() => {
  vi.stubGlobal('Date', HermesLikeDate);
  vi.spyOn(Intl.DateTimeFormat.prototype, 'formatToParts').mockImplementation(() => {
    throw new Error('formatToParts is not available');
  });
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('the datetime module works on an engine like Hermes', () => {
  it('the fake engine really cannot parse the text dayjs used to read', () => {
    expect(Number.isNaN(new Date('10/2/2026, 2:30:00 PM').getTime())).toBe(true);
  });

  it('the gallery line: 12:30Z in Lubumbashi is 14:30', () => {
    expect(
      formatTime('2026-10-02T12:30:00Z', { locale: 'en', timeZone: 'Africa/Lubumbashi' }),
    ).toBe('14:30');
  });

  it('a corrected "now" (a Date) is shown too', () => {
    const now = new Date(RealDate.UTC(2026, 9, 2, 12, 30, 0));
    expect(formatTime(now, { locale: 'fr', timeZone: 'Africa/Lubumbashi' })).toBe('14:30');
  });

  it('other zones, with a clock change (Paris in summer and winter)', () => {
    const paris = { locale: 'fr', timeZone: 'Europe/Paris' } as const;
    expect(formatTime('2026-07-01T12:00:00Z', paris)).toBe('14:00');
    expect(formatTime('2026-01-01T12:00:00Z', paris)).toBe('13:00');
  });

  it('midnight is 00:00, never 24:00', () => {
    expect(
      formatTime('2026-10-01T22:00:00Z', { locale: 'en', timeZone: 'Africa/Lubumbashi' }),
    ).toBe('00:00');
  });

  it('the calendar day and the long date follow the zone', () => {
    expect(toLocalDate('2026-10-01T23:30:00Z', 'Africa/Lubumbashi')).toBe('2026-10-02');
    expect(
      formatLongDate('2026-10-02T12:30:00Z', { locale: 'en', timeZone: 'Africa/Lubumbashi' }),
    ).toBe('Friday 2 October 2026 at 14:30');
  });

  it('a slot of the doctor becomes the right instant', () => {
    expect(localToInstant('2026-10-02', '14:30', 'Africa/Lubumbashi').toISOString()).toBe(
      '2026-10-02T12:30:00.000Z',
    );
    expect(localToInstant('2026-01-15', '09:00', 'Europe/Paris').toISOString()).toBe(
      '2026-01-15T08:00:00.000Z',
    );
  });

  it('the doctor time is mentioned when the zones differ', () => {
    const text = formatTimeWithDoctorTime('2026-01-01T12:00:00Z', {
      locale: 'en',
      patientTimeZone: 'Africa/Lubumbashi',
      doctorTimeZone: 'Europe/Paris',
    });
    expect(text).toBe('14:00 (Paris time: 13:00)');
  });
});
