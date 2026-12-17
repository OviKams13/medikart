import { createSlice, type PayloadAction } from '@reduxjs/toolkit';

/** Where the user is in the sign-in flow. Decides which root screen exists (report §7.1). */
export type SessionStatus = 'restoring' | 'signedOut' | 'signedIn';

/**
 * Why the person was signed out without asking (5.13, 5.14). The login screen explains it once.
 * `sessionExpired`: the server kept refusing the token after a refresh. `accountDeleted`: the
 * account no longer exists (code `ACCOUNT_DELETED`).
 */
export type SessionNotice = 'sessionExpired' | 'accountDeleted';

export type SessionState = { status: SessionStatus; notice: SessionNotice | null };

// Every launch starts at `restoring` (the splash). `useStartup` (app/startup) leaves it once the
// session is restored and the version checked. The Firebase session itself is kept by Firebase,
// not here.
const initialState: SessionState = { status: 'restoring', notice: null };

export const sessionSlice = createSlice({
  name: 'session',
  initialState,
  reducers: {
    sessionStatusChanged(state, action: PayloadAction<SessionStatus>) {
      state.status = action.payload;
      // A new session starts clean.
      if (action.payload === 'signedIn') state.notice = null;
    },
    /**
     * The session was ended by the app, not by the person: keep the reason and, if they were
     * signed in, send them to the login. While `restoring` the status is left alone (the startup
     * decides when the splash ends); while signed out only the reason is kept.
     */
    sessionEnded(state, action: PayloadAction<SessionNotice>) {
      state.notice = action.payload;
      if (state.status === 'signedIn') state.status = 'signedOut';
    },
    /** The person chose to sign out: no explanation to show. */
    loggedOut(state) {
      state.status = 'signedOut';
      state.notice = null;
    },
    noticeDismissed(state) {
      state.notice = null;
    },
  },
});

export const { sessionStatusChanged, sessionEnded, loggedOut, noticeDismissed } =
  sessionSlice.actions;
