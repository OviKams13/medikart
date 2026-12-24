import { FlatList } from 'react-native';
import { act } from 'react-test-renderer';
import { errorBody, routedAdapter, type FakeReply } from '../api/testUtils';
import { byTestId, press, queryTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { searchSubmitted } from '../app/store';
import { changeLanguage, initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { SearchScreen, type SearchScreenProps } from './SearchScreen';
import { doctor, page, pause, settle } from './testUtils';

initI18n();

const navigate = jest.fn();
const goBack = jest.fn();
let rendered: RenderedScreen | undefined;

beforeEach(() => {
  navigate.mockClear();
  goBack.mockClear();
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
});
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

async function show(
  reply: (params: Record<string, unknown>) => FakeReply = () => ({
    data: page([doctor('a'), doctor('b')]),
  }),
) {
  const adapter = routedAdapter(({ params }) => reply(params));
  const navigation = { navigate, goBack } as unknown as SearchScreenProps['navigation'];
  const route = { key: 'Search', name: 'Search' } as SearchScreenProps['route'];
  rendered = await renderScreen(<SearchScreen navigation={navigation} route={route} />, {
    adapter,
  });
  await settle(rendered);
  return { tree: rendered.tree, adapter };
}

const type = async (text: string) => {
  await act(async () => byTestId(rendered!.tree, 'search-input').props.onChangeText(text));
};
/** Past the 300 ms debounce, then the answer. */
const searchDone = async () => {
  await pause(350);
  await settle(rendered!);
};
const recents = () => rendered!.services.store.getState().search.recent;

describe('SearchScreen (6.11, EF-10)', () => {
  test('autofocused field, back arrow, and "type to search" without recent searches', async () => {
    const { tree, adapter } = await show();
    expect(byTestId(tree, 'search-input').props.autoFocus).toBe(true);
    expect(textOf(tree)).toContain(fr.catalog.typeToSearch);
    expect(textOf(tree)).not.toContain(fr.catalog.recentSearches);
    expect(adapter.calls).toHaveLength(0);
    await press(byTestId(tree, 'search-back'));
    expect(goBack).toHaveBeenCalled();
  });

  test('one character asks nothing', async () => {
    const { adapter } = await show();
    await type('e');
    await searchDone();
    expect(adapter.calls).toHaveLength(0);
  });

  test('searches once, 300 ms after the last key, with the text without extra spaces', async () => {
    const { tree, adapter } = await show();
    await type('el');
    await pause(100);
    await type('elo');
    await pause(100);
    await type('  elo  ka ');
    expect(adapter.calls).toHaveLength(0);
    expect(byTestId(tree, 'search-loading')).toBeDefined();
    await searchDone();
    expect(adapter.calls).toHaveLength(1);
    expect(adapter.calls[0].url).toBe('/doctors/search');
    expect(adapter.calls[0].params).toEqual({ q: 'elo ka', page: 0, size: 20 });
    expect(byTestId(tree, 'doctor-card-a')).toBeDefined();
  });

  test('says when nothing is found', async () => {
    const { tree } = await show(() => ({ data: page([]) }));
    await type('zzz');
    await searchDone();
    expect(byTestId(tree, 'search-empty')).toBeDefined();
    expect(textOf(tree)).toContain('zzz');
  });

  test('shows the translated error with a retry', async () => {
    let fail = true;
    const { tree } = await show(() =>
      fail ? { status: 422, data: errorBody('VALIDATION_ERROR') } : { data: page([doctor('a')]) },
    );
    await type('elo');
    await searchDone();
    expect(textOf(tree)).toContain(fr.errors.VALIDATION_ERROR);
    fail = false;
    await press(byTestId(tree, 'retry'));
    await settle(rendered!);
    expect(byTestId(tree, 'doctor-card-a')).toBeDefined();
    expect(queryTestId(tree, 'search-error')).toBeUndefined();
  });

  test('loads the next page when the end approaches', async () => {
    const { tree, adapter } = await show((params) => ({
      data:
        params.page === 0
          ? page([doctor('a')], { hasNext: true })
          : page([doctor('b')], { page: 1 }),
    }));
    await type('elo');
    await searchDone();
    await act(async () => tree.root.findByType(FlatList).props.onEndReached());
    await settle(rendered!);
    expect(adapter.calls.at(-1)?.params).toEqual({ q: 'elo', page: 1, size: 20 });
    expect(byTestId(tree, 'doctor-card-b')).toBeDefined();
    await act(async () => tree.root.findByType(FlatList).props.onEndReached());
    await settle(rendered!);
    expect(adapter.calls).toHaveLength(2);
  });

  test('a search is remembered when validated: keyboard key or result opened', async () => {
    const { tree } = await show();
    await type('toux');
    await searchDone();
    expect(recents()).toEqual([]);
    await act(async () => byTestId(tree, 'search-input').props.onSubmitEditing());
    expect(recents()).toEqual(['toux']);

    await type('elo');
    await searchDone();
    await press(byTestId(tree, 'doctor-card-b'));
    expect(navigate).toHaveBeenCalledWith('DoctorProfile', { doctorId: 'b' });
    expect(recents()).toEqual(['elo', 'toux']);
  });

  test('recent searches: listed, searched again on press, removed by "Clear"', async () => {
    const { tree, adapter } = await show();
    await act(async () => {
      rendered!.services.store.dispatch(searchSubmitted('toux'));
      rendered!.services.store.dispatch(searchSubmitted('fievre'));
    });
    expect(textOf(tree)).toContain(fr.catalog.recentSearches);

    await press(byTestId(tree, 'recent-toux'));
    expect(byTestId(tree, 'search-input').props.value).toBe('toux');
    await searchDone();
    expect(adapter.calls.at(-1)?.params).toMatchObject({ q: 'toux' });
    expect(recents()).toEqual(['toux', 'fievre']);

    await press(byTestId(tree, 'search-clear-field'));
    await press(byTestId(tree, 'search-clear-recent'));
    expect(recents()).toEqual([]);
    expect(textOf(tree)).not.toContain(fr.catalog.recentSearches);
  });
});
