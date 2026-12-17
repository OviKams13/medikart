import { getAuth, GoogleAuthProvider, signInWithCredential } from '@react-native-firebase/auth';
import {
  GoogleSignin,
  isErrorWithCode,
  statusCodes,
} from '@react-native-google-signin/google-signin';
import { ApiClientError } from '../api';
import { errorCodeOf } from './firebase';

/**
 * Google sign-in (report EF-05, plan 5.11), for patients: doctors and administrators sign in with
 * email and password on the dashboard. The free "Original" Google Sign-In API gives an ID token,
 * which Firebase exchanges for its own session; our server only ever sees the Firebase token.
 */

/** The value of the flavor resource has not been filled in yet (see `google_auth.xml`). */
export class GoogleNotConfiguredError extends Error {
  constructor() {
    super('The Google web client id of this build is not set.');
    this.name = 'GoogleNotConfiguredError';
  }
}

/** A real OAuth client id, as opposed to the placeholder or nothing. */
export function isWebClientId(value: string | null | undefined): value is string {
  return /^[\w-]+\.apps\.googleusercontent\.com$/.test(value ?? '');
}

/**
 * Opens the Google account chooser and signs in to Firebase with the chosen account.
 * Returns `false` when the person closed the dialog (not an error) or a sign-in is already open.
 */
export async function signInWithGoogle(webClientId: string | null): Promise<boolean> {
  if (!isWebClientId(webClientId)) throw new GoogleNotConfiguredError();
  GoogleSignin.configure({ webClientId });
  try {
    await GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
    // Forget the last Google account, so the chooser is offered every time.
    await GoogleSignin.signOut().catch(() => null);
    const response = await GoogleSignin.signIn();
    if (response.type === 'cancelled') return false;
    const { idToken } = response.data;
    if (!idToken) throw new Error('Google returned no ID token.');
    await signInWithCredential(getAuth(), GoogleAuthProvider.credential(idToken));
    return true;
  } catch (error) {
    if (
      isErrorWithCode(error) &&
      (error.code === statusCodes.SIGN_IN_CANCELLED || error.code === statusCodes.IN_PROGRESS)
    ) {
      return false;
    }
    throw error;
  }
}

export type GoogleErrorKey =
  'googleNotConfigured' | 'googlePlayServices' | 'googleNetwork' | 'googleDisabled' | 'googleError';

/** The message of a failure that came from Google or Firebase. `null` for a failure of our API. */
export function googleErrorKey(error: unknown): GoogleErrorKey | null {
  if (error instanceof ApiClientError) return null;
  if (error instanceof GoogleNotConfiguredError) return 'googleNotConfigured';
  const code = errorCodeOf(error);
  if (code === statusCodes.PLAY_SERVICES_NOT_AVAILABLE) return 'googlePlayServices';
  // 7 = Google Play services NETWORK_ERROR.
  if (code === '7' || code === 'auth/network-request-failed') return 'googleNetwork';
  if (code === 'auth/user-disabled') return 'googleDisabled';
  return 'googleError';
}
