import { act } from 'react-test-renderer';
import { FlatList } from 'react-native';
import { routedAdapter, errorBody, type FakeReply } from '../api/testUtils';
import { byTestId, press, queryTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { HomeScreen, type HomeScreenProps } from './HomeScreen';
import { account, doctor, page, pause, settle, SYMPTOMS } from './testUtils';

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

async function show(doctors: FakeReply = { data: page([doctor('a'), doctor('b')]) }) {
  const adapter = routedAdapter(({ url }) => {
    if (url === '/users/me') return account;
    if (url === '/symptoms') return { data: SYMPTOMS };
    return doctors;
  });
  const navigation = { navigate } as unknown as HomeScreenProps['navigation'];
  const route = { key: 'Home', name: 'Home' } as HomeScreenProps['route'];
  rendered = await renderScreen(<HomeScreen navigation={navigation} route={route} />, { adapter });
  await settle(rendered);
  return { tree: rendered.tree, adapter };
}

describe('HomeScreen (6.9, EF-08)', () => {
  test('greets the person by their real name, never "Username"', async () => {
    const { tree } = await show();
    expect(textOf(tree)).toContain(fr.catalog.greeting);
    expect(textOf(tree)).toContain('Marie Kabila');
    expect(textOf(tree)).not.toContain('Username');
  });

  test('forgets the account once the screen is gone (the next person must not see it)', async () => {
    await show();
    const { queryClient } = rendered!.services;
    expect(queryClient.getQueryData(['me'])).toBeDefined();
    await act(async () => rendered!.tree.unmount());
    await pause(5);
    expect(queryClient.getQueryData(['me'])).toBeUndefined();
    queryClient.clear();
    rendered = undefined;
  });

  test('shows the Top Doctors with name, specialty, rating or "New", and fee', async () => {
    const { tree } = await show({
      data: page([
        doctor('a', { fullName: 'Grâce Mwamba', ratingAvg: 4.8, reviewsCount: 3 }),
        doctor('b', { fee: { amount: 45000, currency: 'CDF' } }),
      ]),
    });
    const text = textOf(tree);
    expect(text).toContain(fr.catalog.topDoctors);
    expect(text).toContain('Dr Grâce Mwamba');
    expect(text).toContain('Pédiatrie');
    expect(text).toContain('4,8');
    expect(text).toContain(fr.catalog.newDoctor);
    expect(text).toContain('20 USD');
    expect(text).toContain('45 000 CDF');
    expect(byTestId(tree, 'doctor-card-a').props.accessibilityLabel).toContain('Note 4,8 sur 5');
  });

  test('asks the server for the first 10 doctors and lays them out in a horizontal list', async () => {
    const { tree, adapter } = await show();
    const call = adapter.calls.find((c) => c.url === '/doctors');
    expect(call?.params).toEqual({ symptom: undefined, size: 10 });
    expect(tree.root.findByType(FlatList).props.horizontal).toBe(true);
  });

  test('opens the profile, the search, the notifications and the full list', async () => {
    const { tree } = await show();
    await press(byTestId(tree, 'doctor-card-b'));
    expect(navigate).toHaveBeenLastCalledWith('DoctorProfile', { doctorId: 'b' });
    await press(byTestId(tree, 'home-search'));
    expect(navigate).toHaveBeenLastCalledWith('Search');
    await press(byTestId(tree, 'home-notifications'));
    expect(navigate).toHaveBeenLastCalledWith('Notifications');
    await press(byTestId(tree, 'home-see-all'));
    expect(navigate).toHaveBeenLastCalledWith('Doctors', undefined);
  });

  test('says so when there is no doctor', async () => {
    const { tree } = await show({ data: page([]) });
    expect(byTestId(tree, 'home-empty')).toBeDefined();
    expect(textOf(tree)).toContain(fr.catalog.noDoctors);
  });

  test('shows the translated error with a retry that loads again', async () => {
    let fail = true;
    const adapter = routedAdapter(({ url }) => {
      if (url === '/users/me') return account;
      if (url === '/symptoms') return { data: SYMPTOMS };
      return fail
        ? { status: 422, data: errorBody('VALIDATION_ERROR') }
        : { data: page([doctor('a')]) };
    });
    const navigation = { navigate } as unknown as HomeScreenProps['navigation'];
    const route = { key: 'Home', name: 'Home' } as HomeScreenProps['route'];
    rendered = await renderScreen(<HomeScreen navigation={navigation} route={route} />, {
      adapter,
    });
    await settle(rendered);
    expect(textOf(rendered.tree)).toContain(fr.errors.VALIDATION_ERROR);

    fail = false;
    await press(byTestId(rendered.tree, 'retry'));
    await settle(rendered);
    expect(queryTestId(rendered.tree, 'home-error')).toBeUndefined();
    expect(byTestId(rendered.tree, 'doctor-card-a')).toBeDefined();
  });

  test('follows the language', async () => {
    await act(() => changeLanguage('en'));
    const { tree } = await show({ data: page([doctor('a', { ratingAvg: 4.5 })]) });
    expect(textOf(tree)).toContain(en.catalog.topDoctors);
    expect(textOf(tree)).toContain('4.5');
  });
});
