// Timezone arithmetic that does not depend on how the JavaScript engine parses date TEXT.
//
// Why this file exists: the dayjs timezone plugin turns `date.toLocaleString('en-US', {timeZone})`
// (for example "10/2/2026, 2:30:00 PM") back into a Date with `new Date(text)`. Hermes, the engine
// of React Native, cannot parse that text, so every time shown in a timezone was "Invalid Date" on
// the phone (found on the emulator, 2026-12-15). Node parses it, so the tests did not see it.
//
// Here the offset of a timezone is read from the numbers of an Intl format and computed with
// `Date.UTC`: no text is ever parsed back into a date, and `formatToParts` (not documented for
// Hermes) is not used.
import { InvalidDateTimeError, type TimeZone } from './types';

const formatters = new Map<TimeZone, Intl.DateTimeFormat>();

function formatterFor(timeZone: TimeZone): Intl.DateTimeFormat {
  let formatter = formatters.get(timeZone);
  if (!formatter) {
    formatter = new Intl.DateTimeFormat('en-US', {
      timeZone,
      hourCycle: 'h23',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
    formatters.set(timeZone, formatter);
  }
  return formatter;
}

/**
 * The wall clock of an instant in a timezone, read as if it were UTC (milliseconds).
 * `en-US` numeric output is always month, day, year, hour, minute, second: the six numbers of the
 * text are read in that order, whatever the separators or spaces the engine puts between them.
 */
function wallClockAsUtc(timestamp: number, timeZone: TimeZone): number {
  const text = formatterFor(timeZone).format(new Date(timestamp));
  const numbers = text.match(/\d+/g);
  if (!numbers || numbers.length !== 6) {
    throw new InvalidDateTimeError(`Cannot read the time in ${timeZone}: "${text}"`);
  }
  const [month, day, year, hour, minute, second] = numbers.map(Number) as [
    number,
    number,
    number,
    number,
    number,
    number,
  ];
  // Some engines write midnight as 24:00 even with a 0-23 hour cycle.
  const date = new Date(0);
  date.setUTCFullYear(year, month - 1, day);
  date.setUTCHours(hour === 24 ? 0 : hour, minute, second, 0);
  return date.getTime();
}

/** Offset of the timezone from UTC at an instant, in minutes (Lubumbashi: 120). */
export function zoneOffsetMinutes(timestamp: number, timeZone: TimeZone): number {
  const wall = wallClockAsUtc(timestamp, timeZone);
  const whole = Math.floor(timestamp / 1000) * 1000;
  return (wall - whole) / 60_000;
}

/**
 * The instant at which a wall clock (read as if UTC, in milliseconds) shows in a timezone.
 * Same rules as the dayjs plugin it replaces: the offset in force now is the first guess (it picks
 * the occurrence in an ambiguous autumn hour); a time skipped by a clock change is moved forward.
 */
export function wallClockToInstant(wallAsUtc: number, timeZone: TimeZone): number {
  const guess = zoneOffsetMinutes(Date.now(), timeZone);
  let instant = wallAsUtc - guess * 60_000;
  const second = zoneOffsetMinutes(instant, timeZone);
  if (second === guess) return instant;
  instant -= (second - guess) * 60_000;
  const third = zoneOffsetMinutes(instant, timeZone);
  if (third === second) return instant;
  return wallAsUtc - Math.min(second, third) * 60_000;
}
