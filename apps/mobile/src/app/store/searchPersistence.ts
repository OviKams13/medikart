import type { Store } from '@reduxjs/toolkit';
import type { StorageLike } from './persistence';
import { recentSearchesHydrated, type SearchState } from './searchSlice';

/** Its own key: the recent searches change often and do not concern the device state. */
export const RECENT_SEARCHES_KEY = 'recent-searches';

/** What was stored. Anything unreadable or of another shape counts as no recent search. */
export function readRecentSearches(raw: string | null): string[] {
  if (raw === null) return [];
  try {
    const parsed: unknown = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.filter((item) => typeof item === 'string') : [];
  } catch {
    return [];
  }
}

type SearchStore = Store<{ search: SearchState }>;

/**
 * Loads the recent searches from the device storage, then saves every later change. Same rules as
 * `attachPersistence`: a failed read or write never blocks the app, and nothing is logged.
 */
export function attachRecentSearches(store: SearchStore, storage: StorageLike): Promise<void> {
  let lastSaved: string | null = null;
  let queue: Promise<void> = Promise.resolve();

  store.subscribe(() => {
    const { hydrated, recent } = store.getState().search;
    if (!hydrated) return;
    const value = JSON.stringify(recent);
    if (value === lastSaved) return;
    lastSaved = value;
    queue = queue.then(() => storage.setItem(RECENT_SEARCHES_KEY, value)).catch(() => undefined);
  });

  return storage
    .getItem(RECENT_SEARCHES_KEY)
    .then(readRecentSearches, () => [])
    .then((loaded) => {
      // After a clear that happened first, this writes the empty list over the stored one.
      store.dispatch(recentSearchesHydrated(loaded));
    });
}
