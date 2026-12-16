import * as firebaseAuth from '@react-native-firebase/auth';
import { act } from 'react-test-renderer';
import { fr } from '../i18n/fr';
import { initI18n } from '../i18n';
import { OtpVerificationScreen, type OtpVerificationScreenProps } from './OtpVerificationScreen';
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
const PHONE = '+243812345678';
const navigation = { reset: jest.fn(), goBack: jest.fn() };
let rendered: RenderedScreen;

type Listener = (user: { phoneNumber: string } | null) => void;
let authListener: Listener;

beforeEach(() => {
  jest.useFakeTimers();
  jest.clearAllMocks();
  auth.getAuth.mockReturnValue({ currentUser: null } as never);
  auth.onAuthStateChanged.mockImplementation(((_auth: unknown, listener: Listener) => {
    authListener = listener;
    return jest.fn();
  }) as never);
  auth.signInWithPhoneNumber.mockResolvedValue({ verificationId: 'sms-1' } as never);
  auth.signInWithCredential.mockResolvedValue({} as never);
});

afterEach(async () => {
  await rendered.unmount();
  jest.useRealTimers();
});

async function show(replies: Reply[] = [ACCOUNT]) {
  const server = fakeServer({ 'GET /users/me': replies });
  const props = {
    navigation,
    route: { key: 'otp', name: 'OtpVerification', params: { phone: PHONE } },
  } as unknown as OtpVerificationScreenProps;
  rendered = await renderScreen(<OtpVerificationScreen {...props} />, { adapter: server });
  return server;
}

const tree = () => rendered.tree;
const wait = (ms: number) => act(async () => jest.advanceTimersByTimeAsync(ms));
const type = async (text: string) => {
  await act(async () => byTestId(tree(), 'otp-input').props.onChangeText(text));
  await wait(10);
};
const session = () => rendered.services.store.getState().session.status;
const firebaseError = (code: string) => Object.assign(new Error(code), { code });

test('sends the SMS to the number of the login and shows six boxes, focused', async () => {
  await show();
  expect(auth.signInWithPhoneNumber).toHaveBeenCalledWith(expect.anything(), PHONE);
  expect(textOf(tree())).toContain(fr.screens.otp);
  expect(textOf(tree())).toContain(PHONE);
  expect(byTestId(tree(), 'otp-box-5')).toBeDefined();
  expect(byTestId(tree(), 'otp-input').props).toMatchObject({
    autoFocus: true,
    keyboardType: 'number-pad',
    autoComplete: 'sms-otp',
  });
});

test('a pasted code keeps its digits and is submitted on the sixth, without a button', async () => {
  await show();
  await type('123');
  expect(auth.signInWithCredential).not.toHaveBeenCalled();
  await type('123 456');
  expect(auth.PhoneAuthProvider.credential).toHaveBeenCalledWith('sms-1', '123456');
  expect(auth.signInWithCredential).toHaveBeenCalledTimes(1);
});

test('an existing account opens the session', async () => {
  const server = await show([ACCOUNT]);
  await type('123456');
  expect(server.calls).toEqual(['GET /users/me']);
  expect(session()).toBe('signedIn');
  expect(navigation.reset).not.toHaveBeenCalled();
});

test('no account: profile completion, with the login behind it', async () => {
  await show([NO_ACCOUNT]);
  await type('123456');
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 1,
    routes: [{ name: 'Login' }, { name: 'ProfileCompletion' }],
  });
  expect(session()).not.toBe('signedIn');
});

test('an account without a completed profile goes to profile completion, not into the app', async () => {
  await show([INCOMPLETE]);
  await type('123456');
  expect(navigation.reset).toHaveBeenCalledWith({
    index: 1,
    routes: [{ name: 'Login' }, { name: 'ProfileCompletion' }],
  });
  expect(session()).not.toBe('signedIn');
});

test('the server is unreachable: retry asks the account again, not the code', async () => {
  await show(['offline', ACCOUNT]);
  await type('123456');
  await wait(100);
  expect(textOf(tree())).toContain(fr.errorsFallback.network);
  await press(byTestId(tree(), 'otp-account-retry'));
  await wait(10);
  expect(session()).toBe('signedIn');
  expect(auth.signInWithCredential).toHaveBeenCalledTimes(1);
});

test('the token of the signed-in person is sent to the server', async () => {
  const server = fakeServer({ 'GET /users/me': [ACCOUNT] });
  const spy = jest.fn(server);
  const props = {
    navigation,
    route: { key: 'otp', name: 'OtpVerification', params: { phone: PHONE } },
  } as unknown as OtpVerificationScreenProps;
  rendered = await renderScreen(<OtpVerificationScreen {...props} />, { adapter: spy });
  auth.getAuth.mockReturnValue({ currentUser: { uid: 'u' } } as never);
  await type('123456');
  expect(spy.mock.calls[0][0].headers.Authorization).toBe('Bearer test-id-token');
});

test('Android reads the SMS and signs in by itself: no typing, asked once', async () => {
  const server = await show();
  await act(async () => authListener({ phoneNumber: PHONE }));
  await act(async () => authListener({ phoneNumber: PHONE }));
  await wait(10);
  expect(server.calls).toEqual(['GET /users/me']);
  expect(session()).toBe('signedIn');
});

test('another number signing in is ignored', async () => {
  const server = await show();
  await act(async () => authListener({ phoneNumber: '+243999999999' }));
  expect(server.calls).toEqual([]);
});

test('a session left from before is closed first', async () => {
  auth.getAuth.mockReturnValue({ currentUser: { phoneNumber: PHONE } } as never);
  await show();
  expect(auth.signOut).toHaveBeenCalled();
});

test.each([
  ['auth/invalid-verification-code', fr.otp.errorWrongCode],
  ['auth/session-expired', fr.otp.errorExpired],
  ['auth/too-many-requests', fr.otp.errorTooMany],
  ['auth/network-request-failed', fr.otp.errorNetwork],
  ['auth/internal-error', fr.otp.errorGeneric],
])('%s has its own message', async (code, message) => {
  auth.signInWithCredential.mockRejectedValueOnce(firebaseError(code));
  await show();
  await type('123456');
  expect(textOf(tree())).toContain(message);
  expect(session()).not.toBe('signedIn');
});

test('a wrong code empties the boxes; a new one can be typed', async () => {
  auth.signInWithCredential.mockRejectedValueOnce(firebaseError('auth/invalid-verification-code'));
  await show();
  await type('111111');
  expect(byTestId(tree(), 'otp-input').props.value).toBe('');
  await type('123456');
  expect(session()).toBe('signedIn');
});

test('after a network failure the same code can be sent again with a button', async () => {
  auth.signInWithCredential.mockRejectedValueOnce(firebaseError('auth/network-request-failed'));
  await show();
  await type('123456');
  expect(byTestId(tree(), 'otp-input').props.value).toBe('123456');
  await press(byTestId(tree(), 'otp-retry'));
  await wait(10);
  expect(session()).toBe('signedIn');
});

test('another code can be asked after 30 seconds, not before', async () => {
  await show();
  expect(textOf(tree())).toContain('Renvoyer le code dans 30 s');
  await wait(29_000);
  expect(queryTestId(tree(), 'otp-resend')).toBeUndefined();
  await wait(1_500);
  expect(queryTestId(tree(), 'otp-resend')).toBeDefined();
});

test('resending forces a new SMS, and its code is the one submitted', async () => {
  let observer!: (snapshot: object) => void;
  auth.verifyPhoneNumber.mockReturnValue({
    on: (_event: string, next: (snapshot: object) => void) => {
      observer = next;
    },
  } as never);
  await show();
  await wait(31_000);
  await press(byTestId(tree(), 'otp-resend'));
  expect(auth.verifyPhoneNumber).toHaveBeenCalledWith(expect.anything(), PHONE, 60, true);
  await act(async () => observer({ state: 'sent', verificationId: 'sms-2' }));
  expect(textOf(tree())).toContain('Renvoyer le code dans 30 s');
  await type('654321');
  expect(auth.PhoneAuthProvider.credential).toHaveBeenCalledWith('sms-2', '654321');
});

test('a resent SMS read by Android fills the boxes and submits', async () => {
  auth.verifyPhoneNumber.mockReturnValue({
    on: (_event: string, next: (snapshot: object) => void) =>
      next({ state: 'verified', verificationId: 'sms-3', code: '222333' }),
  } as never);
  await show();
  await wait(31_000);
  await press(byTestId(tree(), 'otp-resend'));
  await wait(10);
  expect(auth.PhoneAuthProvider.credential).toHaveBeenCalledWith('sms-3', '222333');
  expect(session()).toBe('signedIn');
});

test('the SMS cannot be sent: message, and another try at once', async () => {
  auth.signInWithPhoneNumber.mockRejectedValue(firebaseError('auth/too-many-requests'));
  await show();
  expect(textOf(tree())).toContain(fr.otp.errorTooMany);
  expect(queryTestId(tree(), 'otp-resend')).toBeDefined();
});

test('the back arrow returns to the login', async () => {
  await show();
  await press(byTestId(tree(), 'auth-back'));
  expect(navigation.goBack).toHaveBeenCalled();
});
