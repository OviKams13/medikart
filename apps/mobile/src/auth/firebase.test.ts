import { readFileSync } from 'fs';
import { join } from 'path';
import { getApp } from '@react-native-firebase/app';
import { GoogleAuthProvider, getAuth, signOut } from '@react-native-firebase/auth';
import { GoogleSignin } from '@react-native-google-signin/google-signin';
import { getFirebaseProjectId } from './firebase';

const mobileRoot = join(__dirname, '..', '..');
const readText = (...parts: string[]) => readFileSync(join(...parts), 'utf8');

describe('Firebase project of the build (5.2)', () => {
  it('comes from the native Firebase app', () => {
    expect(getFirebaseProjectId()).toBe('medikart-test');
  });

  it('is null when the native Firebase app is missing', () => {
    jest.mocked(getApp).mockImplementationOnce(() => {
      throw new Error('No Firebase App');
    });
    expect(getFirebaseProjectId()).toBeNull();
  });
});

describe('native modules are mocked in jest (5.1)', () => {
  it('provides the Firebase Auth functions used by the login', async () => {
    expect(getAuth().currentUser).toBeNull();
    await expect(signOut(getAuth())).resolves.toBeUndefined();
    expect(GoogleAuthProvider.credential('id-token')).toMatchObject({ idToken: 'id-token' });
  });

  it('provides Google Sign-In through the mock shipped by the library', async () => {
    GoogleSignin.configure({ webClientId: 'web-client-id' });
    await expect(GoogleSignin.hasPlayServices()).resolves.toBe(true);
  });
});

describe('Android Firebase setup (5.2)', () => {
  const rootGradle = readText(mobileRoot, 'android', 'build.gradle');
  const appGradle = readText(mobileRoot, 'android', 'app', 'build.gradle');

  it('applies the google-services plugin', () => {
    expect(rootGradle).toContain('classpath("com.google.gms:google-services:4.5.0")');
    expect(appGradle).toContain('apply plugin: "com.google.gms.google-services"');
  });

  it('has one flavor per Firebase project, with the same application id', () => {
    expect(appGradle).toMatch(/flavorDimensions "environment"/);
    for (const flavor of ['dev', 'staging', 'prod']) {
      expect(appGradle).toMatch(new RegExp(`\\n\\s+${flavor} \\{\\n\\s+dimension "environment"`));
    }
    expect(appGradle).not.toMatch(/applicationIdSuffix/);
    expect(appGradle).toContain('applicationId "com.medikart.patient"');
  });

  it('never builds the prod flavor in debug', () => {
    expect(appGradle).toContain(
      'variantBuilder.flavorName == "prod" && variantBuilder.buildType != "release"',
    );
    expect(appGradle).toContain(
      'debuggableVariants = ["devDebug", "devDebugOptimized", "stagingDebug", "stagingDebugOptimized"]',
    );
  });

  it('keeps every google-services.json out of Git', () => {
    const gitignore = readText(mobileRoot, '..', '..', '.gitignore');
    expect(gitignore.split(/\r?\n/)).toContain('google-services*.json');
  });
});

describe('token provider and restore helpers (5.13)', () => {
  const { getIdToken, onAuthStateChanged } = jest.requireMock('@react-native-firebase/auth');
  const { getFirebaseIdToken, waitForFirebaseUser } = jest.requireActual('./firebase');
  const { SessionLostError } = jest.requireActual('../api');
  const withUser = () =>
    jest.mocked(getAuth).mockReturnValue({ currentUser: { uid: 'u' } } as never);
  const code = (c: string) => Object.assign(new Error(c), { code: c });

  afterEach(() => jest.mocked(getAuth).mockReturnValue({ currentUser: null } as never));

  it('gives no token when nobody is signed in', async () => {
    await expect(getFirebaseIdToken()).resolves.toBeNull();
    expect(getIdToken).not.toHaveBeenCalled();
  });

  it('uses the cached token, and a new one only when asked', async () => {
    withUser();
    getIdToken.mockClear();
    await getFirebaseIdToken();
    await getFirebaseIdToken({ forceRefresh: true });
    expect(getIdToken.mock.calls.map((c: unknown[]) => c[1])).toEqual([false, true]);
  });

  it.each([
    'auth/user-token-expired',
    'auth/invalid-user-token',
    'auth/user-disabled',
    'auth/user-not-found',
  ])('%s means the session is over', async (c) => {
    withUser();
    getIdToken.mockRejectedValueOnce(code(c));
    await expect(getFirebaseIdToken({ forceRefresh: true })).rejects.toBeInstanceOf(
      SessionLostError,
    );
  });

  it('a network failure is passed on as it is: it never means the session is over', async () => {
    withUser();
    const failure = code('auth/network-request-failed');
    getIdToken.mockRejectedValueOnce(failure);
    await expect(getFirebaseIdToken({ forceRefresh: true })).rejects.toBe(failure);
  });

  it('waitForFirebaseUser: the first answer of the listener decides, then it stops listening', async () => {
    const stop = jest.fn();
    onAuthStateChanged.mockImplementationOnce((_a: unknown, listener: (u: unknown) => void) => {
      setTimeout(() => listener({ uid: 'u' }), 0);
      return stop;
    });
    await expect(waitForFirebaseUser()).resolves.toBe(true);
    expect(stop).toHaveBeenCalledTimes(1);
  });

  it('waitForFirebaseUser: nobody answers → nobody signed in', async () => {
    onAuthStateChanged.mockImplementationOnce((_a: unknown, listener: (u: unknown) => void) => {
      listener(null);
      return jest.fn();
    });
    await expect(waitForFirebaseUser()).resolves.toBe(false);
  });

  it('waitForFirebaseUser: a silent Firebase does not block the splash', async () => {
    onAuthStateChanged.mockImplementationOnce(() => jest.fn());
    withUser();
    await expect(waitForFirebaseUser(20)).resolves.toBe(true);
  });
});
