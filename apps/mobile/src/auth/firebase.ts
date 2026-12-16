import { getApp } from '@react-native-firebase/app';
import { getAuth, getIdToken } from '@react-native-firebase/auth';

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

/**
 * The Firebase ID token of the signed-in person, sent by the HTTP client as the bearer token
 * (5.10), or `null` when nobody is signed in. Firebase caches and refreshes it by itself. The
 * forced refresh and single retry after a 401 are 5.13.
 */
export async function getFirebaseIdToken(): Promise<string | null> {
  const user = getAuth().currentUser;
  return user ? getIdToken(user) : null;
}

/** The `code` of a Firebase or Google error (`auth/session-expired`, `7`...), or `''`. */
export function errorCodeOf(error: unknown): string {
  const code = (error as { code?: unknown } | null | undefined)?.code;
  return typeof code === 'string' ? code : '';
}
