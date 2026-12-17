import * as firebaseAuth from '@react-native-firebase/auth';
import { GoogleSignin } from '@react-native-google-signin/google-signin';
import { act } from 'react-test-renderer';
import { sessionStatusChanged } from '../app/store';
import { initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { SettingsScreen } from '../profile';
import { useAuthWatch } from './useLogout';
import { byTestId, press, renderScreen, type RenderedScreen } from './testUtils';

initI18n();

const auth = jest.mocked(firebaseAuth);
const googleSignOut = jest.spyOn(GoogleSignin, 'signOut');
let rendered: RenderedScreen;
afterEach(async () => {
  await rendered.unmount();
});
beforeEach(() => jest.clearAllMocks());

const state = () => rendered.services.store.getState().session;

describe('logout from the settings (5.13)', () => {
  test('signs out of Firebase and Google, shows the login, forgets the loaded data', async () => {
    rendered = await renderScreen(<SettingsScreen />);
    await act(async () => {
      rendered.services.store.dispatch(sessionStatusChanged('signedIn'));
    });
    rendered.services.queryClient.setQueryData(['appointments'], [{ id: 'a1' }]);

    await press(byTestId(rendered.tree, 'settings-logout'));

    expect(state()).toEqual({ status: 'signedOut', notice: null });
    expect(auth.signOut).toHaveBeenCalledTimes(1);
    expect(googleSignOut).toHaveBeenCalledTimes(1);
    expect(rendered.services.queryClient.getQueryData(['appointments'])).toBeUndefined();
  });

  test('the button is labelled in the language of the app', async () => {
    rendered = await renderScreen(<SettingsScreen />);
    expect(byTestId(rendered.tree, 'settings-logout').props.accessibilityLabel).toBe(
      fr.settings.logout,
    );
  });

  test('a Firebase failure while leaving does not keep the person signed in', async () => {
    auth.signOut.mockRejectedValueOnce(new Error('auth/internal-error'));
    rendered = await renderScreen(<SettingsScreen />);
    await act(async () => {
      rendered.services.store.dispatch(sessionStatusChanged('signedIn'));
    });
    await press(byTestId(rendered.tree, 'settings-logout'));
    expect(state().status).toBe('signedOut');
  });
});

describe('a session that Firebase ends by itself (5.13)', () => {
  type Listener = (user: unknown) => void;
  let listener: Listener | undefined;

  function Watcher() {
    useAuthWatch();
    return null;
  }

  async function show(status: 'signedIn' | 'signedOut') {
    listener = undefined;
    auth.onAuthStateChanged.mockImplementation(((_a: unknown, l: Listener) => {
      listener = l;
      return jest.fn();
    }) as never);
    rendered = await renderScreen(<Watcher />);
    await act(async () => {
      rendered.services.store.dispatch(sessionStatusChanged(status));
    });
  }

  test('a person seen signed in who disappears is sent to the login, with the reason', async () => {
    await show('signedIn');
    await act(async () => listener?.({ uid: 'u' }));
    await act(async () => listener?.(null));
    expect(state()).toEqual({ status: 'signedOut', notice: 'sessionExpired' });
  });

  test('nobody from the start (the dev menu opened the app) changes nothing', async () => {
    await show('signedIn');
    await act(async () => listener?.(null));
    expect(state()).toEqual({ status: 'signedIn', notice: null });
  });

  test('nothing is watched while signed out', async () => {
    await show('signedOut');
    expect(listener).toBeUndefined();
  });
});
