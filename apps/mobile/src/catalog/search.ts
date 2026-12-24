import { useLocale } from '../i18n';
import { useDoctorPages } from './api';

export const SEARCH_DEBOUNCE_MS = 300;
/** Report EF-10: the search starts at 2 characters (the server answers QUERY_TOO_SHORT below). */
export const MIN_SEARCH_LENGTH = 2;
/** The server refuses longer text. */
export const MAX_SEARCH_LENGTH = 100;

/** What is sent: no outer spaces, single spaces inside. */
export function tidyQuery(typed: string): string {
  return typed.replace(/\s+/g, ' ').trim();
}

export function useDoctorSearch(query: string) {
  const locale = useLocale();
  return useDoctorPages(
    ['doctors', 'search', locale, query],
    '/doctors/search',
    { q: query },
    query.length >= MIN_SEARCH_LENGTH,
  );
}
