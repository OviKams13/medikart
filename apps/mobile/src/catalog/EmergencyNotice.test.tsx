import { act } from 'react-test-renderer';
import { errorBody, routedAdapter, type FakeReply } from '../api/testUtils';
import { byTestId, renderScreen, textOf } from '../auth/testUtils';
import type { RenderedScreen } from '../auth/testUtils';
import { changeLanguage, initI18n } from '../i18n';
import { en } from '../i18n/en';
import { fr } from '../i18n/fr';
import { DoctorProfileScreen, type DoctorProfileScreenProps } from './DoctorProfileScreen';
import { HomeScreen, type HomeScreenProps } from './HomeScreen';
import { account, page, profile, settle } from './testUtils';

// The home tab asks whether it is focused; there is no navigator here.
jest.mock('@react-navigation/native', () => ({
  ...jest.requireActual('@react-navigation/native'),
  useIsFocused: () => true,
}));

initI18n();

let rendered: RenderedScreen | undefined;

beforeEach(() => {
  jest.spyOn(console, 'warn').mockImplementation(() => undefined);
});
afterEach(async () => {
  await rendered?.unmount();
  rendered = undefined;
  jest.restoreAllMocks();
  await act(() => changeLanguage('fr'));
});

const navigation = { navigate: jest.fn(), goBack: jest.fn() };

async function showHome(failing = false) {
  const adapter = routedAdapter(({ url }): FakeReply => {
    if (failing) return { status: 422, data: errorBody('VALIDATION_ERROR') };
    if (url === '/users/me') return account;
    return { data: url === '/symptoms' ? [] : page([]) };
  });
  rendered = await renderScreen(
    <HomeScreen
      navigation={navigation as unknown as HomeScreenProps['navigation']}
      route={{ key: 'Home', name: 'Home' } as HomeScreenProps['route']}
    />,
    { adapter },
  );
  await settle(rendered);
  return rendered.tree;
}

async function showProfile(reply: FakeReply) {
  rendered = await renderScreen(
    <DoctorProfileScreen
      navigation={navigation as unknown as DoctorProfileScreenProps['navigation']}
      route={
        {
          key: 'DoctorProfile',
          name: 'DoctorProfile',
          params: { doctorId: 'a' },
        } as DoctorProfileScreenProps['route']
      }
    />,
    { adapter: routedAdapter(() => reply) },
  );
  await settle(rendered);
  return rendered.tree;
}

describe('emergency notice (6.14, EF-29)', () => {
  test('on the home screen, even when nothing can be loaded', async () => {
    const tree = await showHome(true);
    expect(byTestId(tree, 'emergency-notice')).toBeDefined();
    expect(textOf(tree)).toContain(fr.emergency.notice);
  });

  test('on the doctor profile, with and without a loaded profile', async () => {
    const tree = await showProfile({ data: profile('a') });
    expect(textOf(tree)).toContain(fr.emergency.notice);
    await rendered!.unmount();

    const failed = await showProfile({ status: 404, data: errorBody('NOT_FOUND') });
    expect(textOf(failed)).toContain(fr.emergency.notice);
  });

  test('in English too', async () => {
    await act(() => changeLanguage('en'));
    expect(textOf(await showHome())).toContain(en.emergency.notice);
  });

  test('gives no phone number in either language', () => {
    for (const text of [fr.emergency.notice, en.emergency.notice]) {
      expect(text).not.toMatch(/\d/);
    }
  });
});
