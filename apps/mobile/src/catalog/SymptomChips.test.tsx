import { act } from 'react-test-renderer';
import { routedAdapter } from '../api/testUtils';
import { byTestId, press, queryTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { changeLanguage, initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { HomeScreen, type HomeScreenProps } from './HomeScreen';
import { account, doctor, page, settle, SYMPTOMS } from './testUtils';

jest.mock('@react-navigation/native', () => ({
  ...jest.requireActual('@react-navigation/native'),
  useIsFocused: () => true,
}));

initI18n();

const navigate = jest.fn();
let rendered: RenderedScreen | undefined;

beforeEach(() => {
  navigate.mockClear();
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
});
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

async function show({ symptomsFail = false } = {}) {
  const adapter = routedAdapter(({ url, params }) => {
    if (url === '/users/me') return account;
    if (url === '/symptoms') {
      return symptomsFail ? { networkError: true } : { data: SYMPTOMS };
    }
    return { data: page([doctor(params.symptom ? `for-${params.symptom}` : 'all')]) };
  });
  const navigation = { navigate } as unknown as HomeScreenProps['navigation'];
  const route = { key: 'Home', name: 'Home' } as HomeScreenProps['route'];
  rendered = await renderScreen(<HomeScreen navigation={navigation} route={route} />, { adapter });
  await settle(rendered);
  return { tree: rendered.tree, adapter };
}

const selected = (tree: RenderedScreen['tree'], id: string) =>
  byTestId(tree, id).props.accessibilityState.selected;

describe('symptom chips (6.10, EF-09)', () => {
  test('"All" first and selected, then the symptoms of the server with their emoji', async () => {
    const { tree } = await show();
    const text = textOf(tree);
    for (const label of ['🔥 Tous', '😣 Fièvre', '😷 Toux', '🤕 Mal de tête', '🤢 Nausées']) {
      expect(text).toContain(label);
    }
    expect(selected(tree, 'chip-all')).toBe(true);
    expect(selected(tree, 'chip-FEVER')).toBe(false);
  });

  test('a chip filters the doctors through the server; "All" removes the filter', async () => {
    const { tree, adapter } = await show();

    await press(byTestId(tree, 'chip-COUGH'));
    await settle(rendered!);
    expect(selected(tree, 'chip-COUGH')).toBe(true);
    expect(selected(tree, 'chip-all')).toBe(false);
    expect(adapter.calls.at(-1)?.params).toEqual({ symptom: 'COUGH', size: 10 });
    expect(byTestId(tree, 'doctor-card-for-COUGH')).toBeDefined();
    expect(queryTestId(tree, 'doctor-card-all')).toBeUndefined();

    await press(byTestId(tree, 'chip-all'));
    await settle(rendered!);
    expect(byTestId(tree, 'doctor-card-all')).toBeDefined();
  });

  test('"See all" carries the selected filter to the full list', async () => {
    const { tree } = await show();
    await press(byTestId(tree, 'chip-NAUSEA'));
    await settle(rendered!);
    await press(byTestId(tree, 'home-see-all'));
    expect(navigate).toHaveBeenLastCalledWith('Doctors', { symptomCode: 'NAUSEA' });
  });

  test('if the symptoms cannot be loaded, "All" stays and the doctors are shown', async () => {
    const { tree } = await show({ symptomsFail: true });
    expect(textOf(tree)).toContain(fr.catalog.allSymptoms);
    expect(queryTestId(tree, 'chip-FEVER')).toBeUndefined();
    expect(byTestId(tree, 'doctor-card-all')).toBeDefined();
  });

  test('the symptoms are asked again in the new language', async () => {
    const { adapter } = await show();
    await act(() => changeLanguage('en'));
    await settle(rendered!);
    const languages = adapter.calls
      .filter((call) => call.url === '/symptoms')
      .map((call) => call.headers['Accept-Language']);
    expect(languages).toEqual(['fr', 'en']);
  });
});
