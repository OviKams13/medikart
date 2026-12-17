import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { getAuth, onAuthStateChanged } from '@react-native-firebase/auth';
import { loggedOut, sessionEnded, useAppDispatch, useAppSelector } from '../app/store';
import { signOutEverywhere } from './firebase';

/**
 * Logout (report EF-07, plan 5.13), from the settings. The session state changes first, so the
 * login screen replaces the app at once and the Firebase sign-out that follows is not mistaken for
 * a session lost by itself (see `useAuthWatch`). What the previous person loaded (appointments,
 * doctors...) is dropped from the cache: the next person must never see it.
 *
 * Not done yet, because the pieces do not exist: removing this phone's push token on the server
 * (notifications, point 13) and deleting local drafts.
 */
export function useLogout(): () => Promise<void> {
  const dispatch = useAppDispatch();
  const queryClient = useQueryClient();
  return async () => {
    dispatch(loggedOut());
    queryClient.clear();
    await signOutEverywhere();
  };
}

/**
 * Firebase can end the session by itself (the account was disabled or removed, the refresh token
 * was revoked): its auth listener then reports nobody. While the app is signed in, that sends the
 * person to the login with an explanation, without waiting for a request to fail. Only a person
 * who was seen signed in and then disappears counts: the dev menu can open the app with nobody.
 */
export function useAuthWatch(): void {
  const dispatch = useAppDispatch();
  const status = useAppSelector((state) => state.session.status);
  useEffect(() => {
    if (status !== 'signedIn') return undefined;
    let sawPerson = false;
    return onAuthStateChanged(getAuth(), (user) => {
      if (user !== null) sawPerson = true;
      else if (sawPerson) dispatch(sessionEnded('sessionExpired'));
    });
  }, [status, dispatch]);
}
