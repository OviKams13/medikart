import * as firebaseAuth from '@react-native-firebase/auth';
import { act } from 'react-test-renderer';
import { initI18n } from '../i18n';
import { fr } from '../i18n/fr';
import { CONSENT_VERSION } from './consent';
import { ProfileCompletionScreen } from './ProfileCompletionScreen';
import { suggestedName } from './profileName';
import { ACCOUNT, CREATED, fakeServer, type Reply } from './testAccount';
import { byTestId, press, renderScreen, textOf, type RenderedScreen } from './testUtils';

initI18n();

const auth = jest.mocked(firebaseAuth);
const DEVICE = {
  onboardingSeen: true,
  consent: { version: CONSENT_VERSION, acceptedAt: '2026-12-16T10:00:00Z' },
};
let rendered: RenderedScreen;

afterEach(async () => {
  await rendered.unmount();
});

async function show(options: { googleName?: string; create?: Reply[]; update?: Reply[] } = {}) {
  auth.getAuth.mockReturnValue({
    currentUser: options.googleName ? { displayName: options.googleName } : null,
  } as never);
  const server = fakeServer({
    'POST /users/me': options.create ?? [CREATED],
    'PATCH /users/me': options.update ?? [ACCOUNT],
  });
  rendered = await renderScreen(<ProfileCompletionScreen />, { adapter: server, device: DEVICE });
  return server;
}

const field = () => byTestId(rendered.tree, 'profile-name');
const type = (text: string) => act(async () => field().props.onChangeText(text));
const save = () => press(byTestId(rendered.tree, 'profile-save'));
const session = () => rendered.services.store.getState().session.status;

test('creates the account with the consent and the device settings, then writes the name', async () => {
  const server = await show();
  await type('  Jeanne Kabila ');
  await save();
  expect(server.calls).toEqual(['POST /users/me', 'PATCH /users/me']);
  expect(server.bodies).toEqual([
    { consentVersion: String(CONSENT_VERSION), locale: 'fr', timezone: 'Africa/Lubumbashi' },
    { displayName: 'Jeanne Kabila' },
  ]);
  expect(session()).toBe('signedIn');
});

test('an account that already exists without a name is completed the same way', async () => {
  // `POST` answers 200 with the account unchanged, then the name is written.
  const server = await show({
    create: [{ status: 200, data: { id: '1', profileCompleted: false } }],
  });
  await type('Jeanne');
  await save();
  expect(server.calls).toEqual(['POST /users/me', 'PATCH /users/me']);
  expect(session()).toBe('signedIn');
});

test('the name of the Google account is proposed; a phone sign-in starts empty', async () => {
  await show({ googleName: 'Jane Doe' });
  expect(field().props.value).toBe('Jane Doe');
  await rendered.unmount();
  await show();
  expect(field().props.value).toBe('');
});

test.each(['', ' ', 'J'])('the name "%s" is refused and nothing is sent', async (name) => {
  const server = await show();
  await type(name);
  await save();
  expect(textOf(rendered.tree)).toContain(fr.profileCompletion.nameError);
  expect(server.calls).toEqual([]);
});

test('the field stops at 60 characters, and a longer Google name is cut', async () => {
  await show();
  expect(field().props.maxLength).toBe(60);
  expect(suggestedName('a'.repeat(80))).toHaveLength(60);
});

test('a refused creation shows the translated error and keeps the screen', async () => {
  const server = await show({
    create: [
      {
        status: 409,
        data: { code: 'EMAIL_EXISTS', message: 'x', details: [], traceId: 'a'.repeat(32) },
      },
    ],
  });
  await type('Jeanne');
  await save();
  expect(textOf(rendered.tree)).toContain(fr.errors.EMAIL_EXISTS);
  expect(server.calls).toEqual(['POST /users/me']);
  expect(session()).not.toBe('signedIn');
});

test('a phone number used by another account has its own message (5.14)', async () => {
  const server = await show({
    create: [
      {
        status: 409,
        data: { code: 'PHONE_EXISTS', message: 'x', details: [], traceId: 'a'.repeat(32) },
      },
    ],
  });
  await type('Jeanne');
  await save();
  expect(textOf(rendered.tree)).toContain(fr.errors.PHONE_EXISTS);
  expect(textOf(rendered.tree)).toContain('numéro de téléphone');
  expect(server.calls).toEqual(['POST /users/me']);
  expect(session()).not.toBe('signedIn');
});

test('an account deleted in the meantime sends the person back to the login, not to a retry', async () => {
  const reset = jest.fn();
  const server = fakeServer({
    'POST /users/me': [
      {
        status: 403,
        data: { code: 'ACCOUNT_DELETED', message: 'x', details: [], traceId: 'a'.repeat(32) },
      },
    ],
  });
  rendered = await renderScreen(<ProfileCompletionScreen navigation={{ reset } as never} />, {
    adapter: server,
    device: DEVICE,
  });
  auth.getAuth.mockReturnValue({ currentUser: { uid: 'u' } } as never); // a token is sent
  await type('Jeanne');
  await save();
  expect(reset).toHaveBeenCalledWith({ index: 0, routes: [{ name: 'Login' }] });
  expect(rendered.services.store.getState().session.notice).toBe('accountDeleted');
  expect(session()).not.toBe('signedIn');
});

test('the name could not be written: saving again repeats both steps', async () => {
  const server = await show({ update: ['offline', ACCOUNT] });
  await type('Jeanne');
  await save();
  expect(textOf(rendered.tree)).toContain(fr.errorsFallback.network);
  await save();
  expect(server.calls).toHaveLength(4);
  expect(session()).toBe('signedIn');
});
