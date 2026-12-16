import { readFileSync } from 'node:fs';
import path from 'node:path';
import * as firebaseAuth from '@react-native-firebase/auth';
import { GoogleSignin, statusCodes } from '@react-native-google-signin/google-signin';
import { initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { isWebClientId } from './google';
import { GoogleWebClientIdContext } from './googleConfig';
import { LoginScreen, type LoginScreenProps } from './LoginScreen';
import { ACCOUNT, fakeServer, INCOMPLETE, NO_ACCOUNT, type Reply } from './testAccount';
import {
  byTestId,
  press,
  queryTestId,
  renderScreen,
  textOf,
  type RenderedScreen,
} from './testUtils';

initI18n();

const auth = jest.mocked(firebaseAuth);
const CLIENT_ID = '123456-abc.apps.googleusercontent.com';
const navigation = { navigate: jest.fn(), reset: jest.fn() };
let rendered: RenderedScreen;

const success = { type: 'success', data: { idToken: 'google-id-token' } } as never;
const failure = (code: string) => Object.assign(new Error(code), { code });

beforeEach(() => {
  jest.clearAllMocks();
  auth.signInWithCredential.mockResolvedValue({} as never);
  jest.spyOn(GoogleSignin, 'configure').mockImplementation(() => undefined);
  jest.spyOn(GoogleSignin, 'hasPlayServices').mockResolvedValue(true);
  jest.spyOn(GoogleSignin, 'signOut').mockResolvedValue(null);
  jest.spyOn(GoogleSignin, 'signIn').mockResolvedValue(success);
});

afterEach(async () => {
  await rendered.unmount();
  jest.restoreAllMocks();
});

async function pressGoogle(replies: Reply[] = [ACCOUNT], clientId: string | null = CLIENT_ID) {
  const server = fakeServer({ 'GET /users/me': replies });
  const props = { navigation, route: { key: 'l', name: 'Login' } } as unknown as LoginScreenProps;
  rendered = await renderScreen(
    <GoogleWebClientIdContext.Provider value={clientId}>
      <LoginScreen {...props} />
    </GoogleWebClientIdContext.Provider>,
    { adapter: server },
  );
  await press(byTestId(rendered.tree, 'login-google'));
  return server;
}

const session = () => rendered.services.store.getState().session.status;
const message = () => queryTestId(rendered.tree, 'login-google-error');

test('signs in to Firebase with the Google ID token, then opens the existing account', async () => {
  const server = await pressGoogle();
  expect(GoogleSignin.configure).toHaveBeenCalledWith({ webClientId: CLIENT_ID });
  expect(auth.GoogleAuthProvider.credential).toHaveBeenCalledWith('google-id-token');
  expect(server.calls).toEqual(['GET /users/me']);
  expect(session()).toBe('signedIn');
});

test('no account yet: profile completion', async () => {
  await pressGoogle([NO_ACCOUNT]);
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 1,
    routes: [{ name: 'Login' }, { name: 'ProfileCompletion' }],
  });
});

test('an account without a completed profile: profile completion', async () => {
  await pressGoogle([INCOMPLETE]);
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 1,
    routes: [{ name: 'Login' }, { name: 'ProfileCompletion' }],
  });
  expect(session()).not.toBe('signedIn');
});

test('closing the Google dialog is not an error', async () => {
  jest.spyOn(GoogleSignin, 'signIn').mockResolvedValue({ type: 'cancelled', data: null } as never);
  const server = await pressGoogle();
  expect(message()).toBeUndefined();
  expect(auth.signInWithCredential).not.toHaveBeenCalled();
  expect(server.calls).toEqual([]);
});

test('a cancellation thrown as an error is not shown either', async () => {
  jest.spyOn(GoogleSignin, 'signIn').mockRejectedValue(failure(statusCodes.SIGN_IN_CANCELLED));
  await pressGoogle();
  expect(message()).toBeUndefined();
});

test.each([
  [statusCodes.PLAY_SERVICES_NOT_AVAILABLE, fr.login.googlePlayServices],
  ['7', fr.login.googleNetwork],
  ['10', fr.login.googleError],
])('Google failure %s shows its message', async (code, text) => {
  jest.spyOn(GoogleSignin, 'signIn').mockRejectedValue(failure(code));
  await pressGoogle();
  expect(textOf(rendered.tree)).toContain(text);
});

test('our server unreachable: the network message', async () => {
  await pressGoogle(['offline']);
  expect(textOf(rendered.tree)).toContain(fr.errorsFallback.network);
  expect(session()).not.toBe('signedIn');
});

test('the placeholder web client id is reported, without opening Google', async () => {
  await pressGoogle([ACCOUNT], 'REPLACE_WITH_WEB_CLIENT_ID_OF_MEDIKART_DEV');
  expect(textOf(rendered.tree)).toContain(fr.login.googleNotConfigured);
  expect(GoogleSignin.signIn).not.toHaveBeenCalled();
});

test('a web client id has the Google format', () => {
  expect(isWebClientId(CLIENT_ID)).toBe(true);
  expect(isWebClientId('')).toBe(false);
  expect(isWebClientId(null)).toBe(false);
});

test.each(['dev', 'staging', 'prod'])(
  'the %s flavor has its own web client id resource',
  (flavor) => {
    const android = path.join(__dirname, '../../android/app/src');
    const xml = readFileSync(path.join(android, flavor, 'res/values/google_auth.xml'), 'utf8');
    expect(xml).toContain('<string name="medikart_google_web_client_id" translatable="false">');
    const activity = readFileSync(
      path.join(android, 'main/java/com/medikart/patient/MainActivity.kt'),
      'utf8',
    );
    expect(activity).toContain('R.string.medikart_google_web_client_id');
  },
);
