import { getApp } from '@react-native-firebase/app';
import { getAuth, getIdToken, onAuthStateChanged, signOut } from '@react-native-firebase/auth';
import { GoogleSignin } from '@react-native-google-signin/google-signin';
import { SessionLostError } from '../api';

/**
 * Firebase project of this build (5.2). The native side reads it from the google-services.json
 * of the Android flavor (dev, staging or prod): JavaScript never holds Firebase settings itself.
 *
 * Returns `null` when the native Firebase app is not available (it should always be in a build
 * that compiled, because the Gradle plugin fails without the file).
 */
export function getFirebaseProjectId(): string | null {
  try {
    return getApp().options.projectId;
  } catch {
    return null;
  }
}

/** Firebase codes that mean the stored session cannot be renewed any more (5.13). */
const SESSION_OVER_CODES = new Set([
  'auth/user-token-expired',
  'auth/invalid-user-token',
  'auth/user-disabled',
  'auth/user-not-found',
  'auth/id-token-revoked',
]);

/**
 * The Firebase ID token of the signed-in person, sent by the HTTP client as the bearer token
 * (5.10), or `null` when nobody is signed in. Firebase caches the token and renews it before it
 * expires; `forceRefresh` (the single retry after a 401, 5.13) asks for a new one now.
 *
 * Throws `SessionLostError` when Firebase refuses to renew the session (the person was disabled
 * or removed, or the refresh token was revoked): the person must sign in again. Any other failure
 * (typically no network) is thrown as it is and never ends the session.
 */
export async function getFirebaseIdToken(options?: {
  forceRefresh?: boolean;
}): Promise<string | null> {
  const user = getAuth().currentUser;
  if (!user) return null;
  try {
    return await getIdToken(user, options?.forceRefresh === true);
  } catch (error) {
    if (SESSION_OVER_CODES.has(errorCodeOf(error))) throw new SessionLostError();
    throw error;
  }
}

/**
 * Firebase keeps the signed-in person on the device. The first answer of the auth listener says
 * who it is (or that nobody is). If Firebase says nothing within `timeoutMs` (it
 * should not happen), whatever `currentUser` holds at that moment decides.
 */
export function waitForFirebaseUser(timeoutMs = 5000): Promise<boolean> {
  return new Promise((resolve) => {
    let done = false;
    let unsubscribe: (() => void) | undefined;
    const finish = (signedIn: boolean) => {
      if (done) return;
      done = true;
      clearTimeout(timer);
      unsubscribe?.();
      resolve(signedIn);
    };
    const timer = setTimeout(() => finish(getAuth().currentUser !== null), timeoutMs);
    unsubscribe = onAuthStateChanged(getAuth(), (user) => finish(user !== null));
    // The listener may have answered before `unsubscribe` was assigned.
    if (done) unsubscribe?.();
  });
}

/** Signs out of Firebase and forgets the last Google account. Never throws: leaving must work. */
export async function signOutEverywhere(): Promise<void> {
  await signOut(getAuth()).catch(() => undefined);
  await GoogleSignin.signOut().catch(() => undefined);
}

/** The `code` of a Firebase or Google error (`auth/session-expired`, `7`...), or `''`. */
export function errorCodeOf(error: unknown): string {
  const code = (error as { code?: unknown } | null | undefined)?.code;
  return typeof code === 'string' ? code : '';
}
