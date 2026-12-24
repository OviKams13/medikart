import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import { loggedOut, sessionEnded } from './sessionSlice';

/** Report EF-10: at most 10 recent searches, without duplicates, kept on the device only. */
export const MAX_RECENT_SEARCHES = 10;

export type SearchState = {
  /** Newest first. */
  recent: string[];
  /** The stored list has been read (or found missing). Nothing is written before. */
  hydrated: boolean;
  /** Cleared before the stored list arrived: that list must not come back. */
  cleared: boolean;
};

export const initialSearchState: SearchState = { recent: [], hydrated: false, cleared: false };

/** Two searches are the same when only case, accents or spaces differ. */
export function searchKey(query: string): string {
  return query
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replace(/\s+/g, ' ')
    .trim();
}

/** The list without repeats or empty entries, at most 10, in the given order. */
export function cleanRecentSearches(queries: string[]): string[] {
  const seen = new Set<string>();
  const kept: string[] = [];
  for (const query of queries) {
    const text = query.replace(/\s+/g, ' ').trim();
    const key = searchKey(text);
    if (key !== '' && !seen.has(key)) {
      seen.add(key);
      kept.push(text);
    }
  }
  return kept.slice(0, MAX_RECENT_SEARCHES);
}

/**
 * The recent searches. A search can name a symptom or a doctor, which is health information:
 * signing out (by choice or not) forgets them, so the next person on the phone does not see them.
 */
export const searchSlice = createSlice({
  name: 'search',
  initialState: initialSearchState,
  reducers: {
    recentSearchesHydrated(state, action: PayloadAction<string[]>) {
      state.hydrated = true;
      // What was typed before the read finished stays first.
      if (!state.cleared) {
        state.recent = cleanRecentSearches([...state.recent, ...action.payload]);
      }
    },
    searchSubmitted(state, action: PayloadAction<string>) {
      state.recent = cleanRecentSearches([action.payload, ...state.recent]);
    },
    recentSearchesCleared(state) {
      state.recent = [];
      state.cleared = true;
    },
  },
  extraReducers: (builder) => {
    for (const end of [loggedOut, sessionEnded]) {
      builder.addCase(end, (state) => {
        state.recent = [];
        state.cleared = true;
      });
    }
  },
});

export const { recentSearchesHydrated, searchSubmitted, recentSearchesCleared } =
  searchSlice.actions;
