import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useEffect, useRef } from 'react';
import { ApiClientError, useApiClient } from '../api';
import type { AuthStackParamList } from '../app/navigation/types';
import { sessionStatusChanged, useAppDispatch } from '../app/store';
import { fetchMyAccount } from './account';

/**
 * What follows a successful Firebase sign-in, by OTP (5.10) or Google (5.11): ask our server for
 * the account. None yet, or one whose profile is not completed (the name was never saved): profile
 * completion (5.12), since the name is mandatory (EF-06). Otherwise the session opens and the root
 * navigator shows the app. Failures are thrown, for the screen to show.
 *
 * A deleted account (`ACCOUNT_DELETED`, 5.14) is not a failure to retry and not a missing account:
 * the HTTP client has already signed the person out and recorded why, and the login screen, which
 * is shown again, says it. Profile completion is never opened for it.
 */
export function useCompleteSignIn(
  navigation: Pick<NativeStackNavigationProp<AuthStackParamList>, 'reset'>,
) {
  const client = useApiClient();
  const dispatch = useAppDispatch();
  const mounted = useRef(true);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);

  return async () => {
    let account;
    try {
      account = await fetchMyAccount(client);
    } catch (error) {
      if (error instanceof ApiClientError && error.code === 'ACCOUNT_DELETED') {
        if (mounted.current) navigation.reset({ index: 0, routes: [{ name: 'Login' }] });
        return;
      }
      throw error;
    }
    // The person left the screen while the server was answering: do not move them.
    if (!mounted.current) return;
    if (account?.profileCompleted) {
      dispatch(sessionStatusChanged('signedIn'));
    } else {
      // The code screen is dropped from the history: Back goes to the login.
      navigation.reset({ index: 1, routes: [{ name: 'Login' }, { name: 'ProfileCompletion' }] });
    }
  };
}
