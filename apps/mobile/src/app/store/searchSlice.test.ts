import { loggedOut, sessionEnded } from './sessionSlice';
import { attachRecentSearches, readRecentSearches, RECENT_SEARCHES_KEY } from './searchPersistence';
import {
  cleanRecentSearches,
  MAX_RECENT_SEARCHES,
  recentSearchesCleared,
  searchSubmitted,
} from './searchSlice';
import { createAppStore } from './store';
import { memoryStorage } from './testStorage';

const flush = () => new Promise((resolve) => setTimeout(resolve, 0));
const recent = (store: ReturnType<typeof createAppStore>) => store.getState().search.recent;

async function attached(saved?: string[]) {
  const storage = memoryStorage();
  if (saved) storage.values.set(RECENT_SEARCHES_KEY, JSON.stringify(saved));
  const store = createAppStore();
  await attachRecentSearches(store, storage);
  return { store, storage };
}

describe('recent searches (6.11, EF-10, D1.6-22)', () => {
  test('newest first, without repeats (case, accents, spaces), at most 10', async () => {
    const { store } = await attached();
    store.dispatch(searchSubmitted('Fièvre'));
    store.dispatch(searchSubmitted('toux'));
    store.dispatch(searchSubmitted('  FIEVRE '));
    expect(recent(store)).toEqual(['FIEVRE', 'toux']);

    for (let i = 0; i < 12; i++) store.dispatch(searchSubmitted(`query ${i}`));
    expect(recent(store)).toHaveLength(MAX_RECENT_SEARCHES);
    expect(recent(store)[0]).toBe('query 11');
    expect(cleanRecentSearches(['', '  '])).toEqual([]);
  });

  test('are kept on the device and read back at the next launch', async () => {
    const { store, storage } = await attached();
    store.dispatch(searchSubmitted('toux'));
    await flush();
    expect(storage.values.get(RECENT_SEARCHES_KEY)).toBe('["toux"]');

    const next = createAppStore();
    await attachRecentSearches(next, storage);
    expect(recent(next)).toEqual(['toux']);
  });

  test('"Clear" empties the list and the storage', async () => {
    const { store, storage } = await attached(['a', 'b']);
    store.dispatch(recentSearchesCleared());
    await flush();
    expect(recent(store)).toEqual([]);
    expect(storage.values.get(RECENT_SEARCHES_KEY)).toBe('[]');
  });

  test.each([
    ['signing out', loggedOut()],
    ['a session ended by the app', sessionEnded('accountDeleted')],
  ])('%s forgets them', async (_name, action) => {
    const { store, storage } = await attached(['toux']);
    store.dispatch(action);
    await flush();
    expect(recent(store)).toEqual([]);
    expect(storage.values.get(RECENT_SEARCHES_KEY)).toBe('[]');
  });

  test('a clear that happens before the read does not bring the old list back', async () => {
    const storage = memoryStorage();
    storage.values.set(RECENT_SEARCHES_KEY, '["old"]');
    const store = createAppStore();
    const loading = attachRecentSearches(store, storage);
    store.dispatch(loggedOut());
    await loading;
    await flush();
    expect(recent(store)).toEqual([]);
    expect(storage.values.get(RECENT_SEARCHES_KEY)).toBe('[]');
  });

  test('unreadable storage counts as no recent search', () => {
    expect(readRecentSearches('{broken')).toEqual([]);
    expect(readRecentSearches('{"a":1}')).toEqual([]);
    expect(readRecentSearches('["a",1,null]')).toEqual(['a']);
    expect(readRecentSearches(null)).toEqual([]);
  });
});
